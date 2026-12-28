import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import type { DesktopTrack } from "./ytmusic";

const AUDIO_EXTS = new Set([".flac", ".wav", ".mp3", ".m4a", ".opus", ".ogg", ".aac", ".webm"]);

const NON_MUSIC_PATH_REGEX =
  /(^|[\\/])(ringtones?|notifications?|alarms?|whatsapp\s*audio|voice\s*notes?|call\s*recordings?|recordings?|podcasts?|audiobooks?|telegram\s*audio|slack|discord\s*cache)([\\/]|$)/i;
const NON_MUSIC_FILE_REGEX = /^(ptt-|aud-\d{8}-wa|call_|voice[\s_-]?note|ringtone|notification|alarm)/i;

const GENERIC_FOLDER_NAMES = new Set([
  "music",
  "audra",
  "audra downloads",
  "downloads",
  "download",
  "desktop",
  "documents",
  "audio",
  "songs",
  "mp3",
  "singles",
  "media",
  "videos",
  "local library",
  "unknown",
  "my music",
]);

const FOLDER_COVER_NAMES = [
  "cover",
  "folder",
  "front",
  "album",
  "artwork",
  "albumart",
  "albumartsmall",
  "thumb",
];

const IMAGE_EXTS = [".jpg", ".jpeg", ".png", ".webp"];

const MAX_META_READ_BYTES = 16 * 1024 * 1024; // 16 MB safety cap for embedded cover tags

export interface LocalScanOptions {
  filterNonMusicAudio?: boolean;
  ignoreShortAudioSec?: number;
  skipNomediaFolders?: boolean;
}

export interface ExtractedArtwork {
  data: Buffer;
  mime: string;
}

interface ParsedAudioMeta {
  title: string | null;
  artist: string | null;
  album: string | null;
  durationSec: number;
  sampleRateHz: number | null;
  bitDepth: number | null;
  bitrateKbps: number | null;
  replayGainTrackDb: number | null;
  replayGainAlbumDb: number | null;
}

// -----------------------------------------------------------------------------
// Image Magic-Byte Sniffing & Decoding Helpers
// -----------------------------------------------------------------------------

export function detectImageMime(buf: Buffer): string | null {
  if (!buf || buf.length < 12) return null;
  if (buf[0] === 0xff && buf[1] === 0xd8 && buf[2] === 0xff) return "image/jpeg";
  if (
    buf[0] === 0x89 &&
    buf[1] === 0x50 &&
    buf[2] === 0x4e &&
    buf[3] === 0x47 &&
    buf[4] === 0x0d &&
    buf[5] === 0x0a &&
    buf[6] === 0x1a &&
    buf[7] === 0x0a
  ) {
    return "image/png";
  }
  if (
    buf.toString("ascii", 0, 4) === "RIFF" &&
    buf.toString("ascii", 8, 12) === "WEBP"
  ) {
    return "image/webp";
  }
  if (buf.toString("ascii", 0, 4) === "GIF8") return "image/gif";
  if (buf[0] === 0x42 && buf[1] === 0x4d) return "image/bmp";
  return null;
}

function findImageStartByMagic(buf: Buffer, fromOffset = 0, maxScan = 512): { offset: number; mime: string } | null {
  const limit = Math.min(buf.length - 12, fromOffset + maxScan);
  for (let i = Math.max(0, fromOffset); i <= limit; i++) {
    if (buf[i] === 0xff && buf[i + 1] === 0xd8 && buf[i + 2] === 0xff) {
      return { offset: i, mime: "image/jpeg" };
    }
    if (
      buf[i] === 0x89 &&
      buf[i + 1] === 0x50 &&
      buf[i + 2] === 0x4e &&
      buf[i + 3] === 0x47 &&
      buf[i + 4] === 0x0d &&
      buf[i + 5] === 0x0a &&
      buf[i + 6] === 0x1a &&
      buf[i + 7] === 0x0a
    ) {
      return { offset: i, mime: "image/png" };
    }
    if (
      buf[i] === 0x52 &&
      buf[i + 1] === 0x49 &&
      buf[i + 2] === 0x46 &&
      buf[i + 3] === 0x46 &&
      buf[i + 8] === 0x57 &&
      buf[i + 9] === 0x45 &&
      buf[i + 10] === 0x42 &&
      buf[i + 11] === 0x50
    ) {
      return { offset: i, mime: "image/webp" };
    }
  }
  return null;
}

function readSyncsafe32(buf: Buffer, offset: number): number {
  return (
    ((buf[offset] & 0x7f) << 21) |
    ((buf[offset + 1] & 0x7f) << 14) |
    ((buf[offset + 2] & 0x7f) << 7) |
    (buf[offset + 3] & 0x7f)
  );
}

function undoUnsync(buf: Buffer): Buffer {
  const out: number[] = [];
  for (let i = 0; i < buf.length; i++) {
    out.push(buf[i]);
    if (buf[i] === 0xff && i + 1 < buf.length && buf[i + 1] === 0x00) {
      i++;
    }
  }
  return Buffer.from(out);
}

function isValidId3FrameId(buf: Buffer, offset: number, len = 4): boolean {
  if (offset + len > buf.length) return false;
  for (let i = 0; i < len; i++) {
    const c = buf[offset + i];
    const ok = (c >= 0x41 && c <= 0x5a) || (c >= 0x30 && c <= 0x39);
    if (!ok) return false;
  }
  return true;
}

function skipEncodedString(buf: Buffer, start: number, encoding: number): number {
  if (encoding === 1 || encoding === 2) {
    // UTF-16 (LE/BE): double-NUL aligned to 2-byte boundary
    for (let i = start; i + 1 < buf.length; i += 2) {
      if (buf[i] === 0x00 && buf[i + 1] === 0x00) {
        return i + 2;
      }
    }
    return buf.length;
  }
  // Latin-1 (0) or UTF-8 (3): single NUL byte
  const idx = buf.indexOf(0x00, start);
  return idx >= 0 ? idx + 1 : buf.length;
}

function decodeId3Text(buf: Buffer): string {
  if (!buf || buf.length < 2) return "";
  const enc = buf[0];
  let payload = buf.subarray(1);
  try {
    if (enc === 0) {
      return payload.toString("latin1").replace(/\0+$/g, "").trim();
    }
    if (enc === 3) {
      return payload.toString("utf8").replace(/\0+$/g, "").trim();
    }
    if (enc === 1 || enc === 2) {
      // UTF-16 with optional BOM
      let isBe = enc === 2;
      if (payload.length >= 2) {
        if (payload[0] === 0xfe && payload[1] === 0xff) {
          isBe = true;
          payload = payload.subarray(2);
        } else if (payload[0] === 0xff && payload[1] === 0xfe) {
          isBe = false;
          payload = payload.subarray(2);
        }
      }
      const evenLen = payload.length - (payload.length % 2);
      if (evenLen <= 0) return "";
      const copy = Buffer.from(payload.subarray(0, evenLen));
      if (isBe) {
        for (let i = 0; i < copy.length; i += 2) {
          const tmp = copy[i];
          copy[i] = copy[i + 1];
          copy[i + 1] = tmp;
        }
      }
      return copy.toString("utf16le").replace(/\0+$/g, "").trim();
    }
  } catch {
    // fallback
  }
  return payload.toString("utf8").replace(/\0+$/g, "").trim();
}

// -----------------------------------------------------------------------------
// Format-Specific Embedded Picture Extractors
// -----------------------------------------------------------------------------

function parseFlacPictureBlock(block: Buffer): { art: ExtractedArtwork; picType: number } | null {
  if (!block || block.length < 36) return null;
  let pos = 0;
  const picType = block.readUInt32BE(pos);
  pos += 4;
  const mimeLen = block.readUInt32BE(pos);
  pos += 4;
  if (pos + mimeLen + 4 > block.length) return null;
  const mimeRaw = block.toString("ascii", pos, pos + mimeLen).trim().toLowerCase();
  pos += mimeLen;
  const descLen = block.readUInt32BE(pos);
  pos += 4 + descLen;
  pos += 16; // width, height, color depth, indexed colors
  if (pos + 4 > block.length) return null;
  const dataLen = block.readUInt32BE(pos);
  pos += 4;
  if (dataLen < 32 || pos + dataLen > block.length) return null;
  const imgBuf = Buffer.from(block.subarray(pos, pos + dataLen));
  const mime = detectImageMime(imgBuf) || (mimeRaw.startsWith("image/") ? mimeRaw : null);
  if (!mime) return null;
  return { art: { data: imgBuf, mime }, picType };
}

function parseVorbisCommentBufferForPicture(
  commentBuf: Buffer,
  startOffset = 0
): ExtractedArtwork | null {
  let pos = startOffset;
  if (pos + 4 > commentBuf.length) return null;
  const vendorLen = commentBuf.readUInt32LE(pos);
  pos += 4 + vendorLen;
  if (pos + 4 > commentBuf.length) return null;
  const count = commentBuf.readUInt32LE(pos);
  pos += 4;

  let fallback: ExtractedArtwork | null = null;
  for (let i = 0; i < count && pos + 4 <= commentBuf.length; i++) {
    const len = commentBuf.readUInt32LE(pos);
    pos += 4;
    if (len <= 0 || pos + len > commentBuf.length) break;
    const entry = commentBuf.toString("utf8", pos, pos + len);
    pos += len;

    const eq = entry.indexOf("=");
    if (eq <= 0) continue;
    const key = entry.slice(0, eq).toUpperCase();
    const val = entry.slice(eq + 1).trim();
    if (key === "METADATA_BLOCK_PICTURE" && val.length > 32) {
      try {
        const decoded = Buffer.from(val, "base64");
        const parsed = parseFlacPictureBlock(decoded);
        if (parsed) {
          if (parsed.picType === 3) return parsed.art;
          if (!fallback) fallback = parsed.art;
        }
      } catch {
        // ignore invalid base64
      }
    } else if (key === "COVERART" && val.length > 32 && !fallback) {
      try {
        const decoded = Buffer.from(val, "base64");
        const mime = detectImageMime(decoded);
        if (mime) fallback = { data: decoded, mime };
      } catch {
        // ignore
      }
    }
  }
  return fallback;
}

function extractId3v2PictureFromBuffer(buf: Buffer): ExtractedArtwork | null {
  if (!buf || buf.length < 20 || buf.toString("ascii", 0, 3) !== "ID3") return null;
  const major = buf[3];
  if (major < 2 || major > 4) return null;
  const flags = buf[5];
  const tagSize = readSyncsafe32(buf, 6);
  const rawBody = buf.subarray(10, Math.min(buf.length, 10 + tagSize));
  const globalUnsync = (flags & 0x80) !== 0;
  const body = globalUnsync && major < 4 ? undoUnsync(rawBody) : rawBody;

  let pos = 0;
  if ((flags & 0x40) !== 0 && body.length >= 6) {
    // Extended header
    if (major === 4) {
      const extSize = readSyncsafe32(body, 0);
      if (extSize >= 6 && extSize < body.length) pos += extSize;
    } else if (major === 3) {
      const extSize = body.readUInt32BE(0);
      if (extSize >= 6 && 4 + extSize < body.length) pos += 4 + extSize;
    }
  }

  let fallback: ExtractedArtwork | null = null;

  if (major === 2) {
    while (pos + 6 < body.length) {
      if (body[pos] === 0x00) break;
      const frameId = body.toString("ascii", pos, pos + 3);
      const frameSize = (body[pos + 3] << 16) | (body[pos + 4] << 8) | body[pos + 5];
      pos += 6;
      if (frameSize <= 0 || pos + frameSize > body.length) break;
      if (frameId === "PIC") {
        const payload = body.subarray(pos, pos + frameSize);
        if (payload.length > 10) {
          const enc = payload[0];
          const picType = payload[4];
          const imgStart = skipEncodedString(payload, 5, enc);
          let imgBuf = payload.subarray(imgStart);
          let mime = detectImageMime(imgBuf);
          if (!mime) {
            const scanned = findImageStartByMagic(payload, 5);
            if (scanned) {
              imgBuf = payload.subarray(scanned.offset);
              mime = scanned.mime;
            }
          }
          if (mime && imgBuf.length >= 32) {
            const art = { data: Buffer.from(imgBuf), mime };
            if (picType === 3) return art;
            if (!fallback) fallback = art;
          }
        }
      }
      pos += frameSize;
    }
    return fallback;
  }

  // ID3v2.3 & ID3v2.4
  while (pos + 10 < body.length) {
    if (body[pos] === 0x00) break;
    if (!isValidId3FrameId(body, pos, 4)) break;
    const frameId = body.toString("ascii", pos, pos + 4);
    let frameSize =
      major === 4 ? readSyncsafe32(body, pos + 4) : body.readUInt32BE(pos + 4);

    // Handle real-world encoders (iTunes/WMP/older taggers) that wrote non-syncsafe sizes in ID3v2.4
    if (major === 4) {
      const rawBe = body.readUInt32BE(pos + 4);
      if (rawBe !== frameSize && pos + 10 + rawBe <= body.length) {
        const syncNext = pos + 10 + frameSize;
        const syncLooksValid =
          syncNext === body.length ||
          (syncNext < body.length && (body[syncNext] === 0x00 || isValidId3FrameId(body, syncNext, 4)));
        const rawNext = pos + 10 + rawBe;
        const rawLooksValid =
          rawNext === body.length ||
          (rawNext < body.length && (body[rawNext] === 0x00 || isValidId3FrameId(body, rawNext, 4)));
        if (!syncLooksValid && rawLooksValid) {
          frameSize = rawBe;
        }
      }
    }

    const frameFlags2 = body[pos + 9];
    pos += 10;
    if (frameSize <= 0 || pos + frameSize > body.length) break;

    if (frameId === "APIC") {
      let payload = body.subarray(pos, pos + frameSize);
      if (major === 4) {
        if ((frameFlags2 & 0x01) !== 0 && payload.length > 4) {
          payload = payload.subarray(4); // Data Length Indicator
        }
        if (((frameFlags2 & 0x02) !== 0 || globalUnsync) && payload.length > 10) {
          payload = undoUnsync(payload);
        }
      }
      if (payload.length > 16) {
        const enc = payload[0];
        const mimeEnd = payload.indexOf(0x00, 1);
        if (mimeEnd > 0 && mimeEnd + 2 < payload.length) {
          const picType = payload[mimeEnd + 1];
          const imgStart = skipEncodedString(payload, mimeEnd + 2, enc);
          let imgBuf = payload.subarray(imgStart);
          let mime = detectImageMime(imgBuf);
          if (!mime) {
            const scanned = findImageStartByMagic(payload, mimeEnd + 2);
            if (scanned) {
              imgBuf = payload.subarray(scanned.offset);
              mime = scanned.mime;
            }
          }
          if (mime && imgBuf.length >= 32) {
            const art = { data: Buffer.from(imgBuf), mime };
            if (picType === 3) return art;
            if (!fallback) fallback = art;
          }
        }
      }
    }
    pos += frameSize;
  }

  return fallback;
}

function extractId3v2PictureFromFd(fd: number, fileSize: number): { art: ExtractedArtwork | null; id3EndOffset: number } {
  const hdr = Buffer.alloc(10);
  if (fileSize < 10 || fs.readSync(fd, hdr, 0, 10, 0) < 10) {
    return { art: null, id3EndOffset: 0 };
  }
  if (hdr.toString("ascii", 0, 3) === "ID3") {
    const tagSize = readSyncsafe32(hdr, 6);
    const totalLen = Math.min(fileSize, Math.min(10 + tagSize, MAX_META_READ_BYTES));
    const buf = Buffer.alloc(totalLen);
    const read = fs.readSync(fd, buf, 0, totalLen, 0);
    return {
      art: extractId3v2PictureFromBuffer(buf.subarray(0, read)),
      id3EndOffset: 10 + tagSize,
    };
  }
  // Check ID3v2.4 appended footer ("3DI") at end of file
  if (fileSize >= 32) {
    const ftr = Buffer.alloc(10);
    if (fs.readSync(fd, ftr, 0, 10, fileSize - 10) === 10 && ftr.toString("ascii", 0, 3) === "3DI") {
      const tagSize = readSyncsafe32(ftr, 6);
      const start = fileSize - 20 - tagSize;
      if (start >= 0 && tagSize + 10 <= MAX_META_READ_BYTES) {
        const buf = Buffer.alloc(tagSize + 10);
        const read = fs.readSync(fd, buf, 0, buf.length, start);
        return { art: extractId3v2PictureFromBuffer(buf.subarray(0, read)), id3EndOffset: 0 };
      }
    }
  }
  return { art: null, id3EndOffset: 0 };
}

function extractFlacPictureFromFd(fd: number, fileSize: number, startOffset = 0): ExtractedArtwork | null {
  if (startOffset + 8 > fileSize) return null;
  const sig = Buffer.alloc(4);
  if (fs.readSync(fd, sig, 0, 4, startOffset) < 4 || sig.toString("ascii", 0, 4) !== "fLaC") {
    return null;
  }

  let offset = startOffset + 4;
  let fallback: ExtractedArtwork | null = null;
  const hdr = Buffer.alloc(4);

  while (offset + 4 <= fileSize) {
    if (fs.readSync(fd, hdr, 0, 4, offset) < 4) break;
    const isLast = (hdr[0] & 0x80) !== 0;
    const blockType = hdr[0] & 0x7f;
    const blockLen = (hdr[1] << 16) | (hdr[2] << 8) | hdr[3];
    offset += 4;
    if (offset + blockLen > fileSize) break;

    if (blockType === 6 && blockLen > 32 && blockLen <= MAX_META_READ_BYTES) {
      const block = Buffer.alloc(blockLen);
      const read = fs.readSync(fd, block, 0, blockLen, offset);
      const parsed = parseFlacPictureBlock(block.subarray(0, read));
      if (parsed) {
        if (parsed.picType === 3) return parsed.art;
        if (!fallback) fallback = parsed.art;
      }
    } else if (blockType === 4 && !fallback && blockLen > 16 && blockLen <= MAX_META_READ_BYTES) {
      const block = Buffer.alloc(blockLen);
      const read = fs.readSync(fd, block, 0, blockLen, offset);
      const vcPic = parseVorbisCommentBufferForPicture(block.subarray(0, read), 0);
      if (vcPic) fallback = vcPic;
    }

    offset += blockLen;
    if (isLast) break;
  }

  return fallback;
}

interface Mp4Box {
  type: string;
  dataStart: number;
  end: number;
}

function listMp4Boxes(fd: number, start: number, end: number): Mp4Box[] {
  const boxes: Mp4Box[] = [];
  let pos = start;
  const hdr = Buffer.alloc(16);

  while (pos + 8 <= end) {
    const read = fs.readSync(fd, hdr, 0, Math.min(16, end - pos), pos);
    if (read < 8) break;
    let size = hdr.readUInt32BE(0);
    const type = hdr.toString("latin1", 4, 8);
    let headerLen = 8;

    if (size === 1) {
      if (read < 16) break;
      const hi = hdr.readUInt32BE(8);
      const lo = hdr.readUInt32BE(12);
      size = hi * 4294967296 + lo;
      headerLen = 16;
    } else if (size === 0) {
      size = end - pos;
    }

    if (size < headerLen || pos + size > end + 1) break;
    const boxEnd = Math.min(end, pos + size);
    boxes.push({ type, dataStart: pos + headerLen, end: boxEnd });
    pos = boxEnd;
  }
  return boxes;
}

function extractMp4PictureFromFd(fd: number, fileSize: number): ExtractedArtwork | null {
  const topBoxes = listMp4Boxes(fd, 0, fileSize);
  const moov = topBoxes.find((b) => b.type === "moov");
  if (!moov) return null;

  const moovChildren = listMp4Boxes(fd, moov.dataStart, moov.end);
  const udta = moovChildren.find((b) => b.type === "udta");
  const metaHost = udta ? listMp4Boxes(fd, udta.dataStart, udta.end) : moovChildren;
  const meta = metaHost.find((b) => b.type === "meta");
  if (!meta) return null;

  // ISO BMFF `meta` is a FullBox (+4 bytes version/flags); QuickTime occasionally omits them
  let metaChildren = listMp4Boxes(fd, meta.dataStart + 4, meta.end);
  if (!metaChildren.some((b) => b.type === "ilst")) {
    metaChildren = listMp4Boxes(fd, meta.dataStart, meta.end);
  }
  const ilst = metaChildren.find((b) => b.type === "ilst");
  if (!ilst) return null;

  const ilstItems = listMp4Boxes(fd, ilst.dataStart, ilst.end);
  const covr = ilstItems.find((b) => b.type === "covr");
  if (!covr) return null;

  const dataBoxes = listMp4Boxes(fd, covr.dataStart, covr.end).filter((b) => b.type === "data");
  for (const db of dataBoxes) {
    const len = db.end - db.dataStart;
    if (len < 32 || len > MAX_META_READ_BYTES) continue;
    const buf = Buffer.alloc(len);
    const read = fs.readSync(fd, buf, 0, len, db.dataStart);
    if (read < 20) continue;
    // Standard MP4 `data` box has 8-byte header (4B type indicator + 4B locale)
    let imgBuf = buf.subarray(8, read);
    let mime = detectImageMime(imgBuf);
    if (!mime) {
      imgBuf = buf.subarray(0, read);
      mime = detectImageMime(imgBuf);
    }
    if (!mime) {
      const scanned = findImageStartByMagic(buf.subarray(0, read), 0, 64);
      if (scanned) {
        imgBuf = buf.subarray(scanned.offset, read);
        mime = scanned.mime;
      }
    }
    if (mime && imgBuf.length >= 32) {
      return { data: Buffer.from(imgBuf), mime };
    }
  }
  return null;
}

function extractOggPictureFromFd(fd: number, fileSize: number): ExtractedArtwork | null {
  const maxBytes = Math.min(fileSize, 6 * 1024 * 1024);
  if (maxBytes < 64) return null;
  const buf = Buffer.alloc(maxBytes);
  const bytesRead = fs.readSync(fd, buf, 0, maxBytes, 0);

  let pos = 0;
  let packetChunks: Buffer[] = [];
  let packetsDone = 0;

  while (pos + 27 <= bytesRead && packetsDone < 3) {
    if (buf.toString("ascii", pos, pos + 4) !== "OggS") break;
    const numSegs = buf[pos + 26];
    const segTableStart = pos + 27;
    const dataStart = segTableStart + numSegs;
    if (dataStart > bytesRead) break;

    let dataPos = dataStart;
    for (let s = 0; s < numSegs; s++) {
      const segLen = buf[segTableStart + s];
      if (dataPos + segLen > bytesRead) return null;
      if (segLen > 0) {
        packetChunks.push(buf.subarray(dataPos, dataPos + segLen));
      }
      dataPos += segLen;
      if (segLen < 255) {
        const packet = Buffer.concat(packetChunks);
        packetChunks = [];
        packetsDone++;

        if (packet.length > 16) {
          if (packet[0] === 0x03 && packet.toString("ascii", 1, 7) === "vorbis") {
            return parseVorbisCommentBufferForPicture(packet, 7);
          }
          if (packet.toString("ascii", 0, 8) === "OpusTags") {
            return parseVorbisCommentBufferForPicture(packet, 8);
          }
        }
      }
    }
    pos = dataPos;
  }

  return null;
}

function extractWavPictureFromFd(fd: number, fileSize: number): ExtractedArtwork | null {
  if (fileSize < 24) return null;
  const riff = Buffer.alloc(12);
  if (fs.readSync(fd, riff, 0, 12, 0) < 12) return null;
  if (riff.toString("ascii", 0, 4) !== "RIFF" || riff.toString("ascii", 8, 12) !== "WAVE") {
    return null;
  }

  let offset = 12;
  const hdr = Buffer.alloc(8);
  while (offset + 8 <= fileSize) {
    if (fs.readSync(fd, hdr, 0, 8, offset) < 8) break;
    const chunkId = hdr.toString("ascii", 0, 4);
    const chunkSize = hdr.readUInt32LE(4);
    offset += 8;
    if (chunkId.toLowerCase() === "id3 " && chunkSize > 20 && chunkSize <= MAX_META_READ_BYTES) {
      const data = Buffer.alloc(Math.min(chunkSize, fileSize - offset));
      const read = fs.readSync(fd, data, 0, data.length, offset);
      const pic = extractId3v2PictureFromBuffer(data.subarray(0, read));
      if (pic) return pic;
    }
    offset += chunkSize + (chunkSize % 2);
  }
  return null;
}

/**
 * Extracts embedded album artwork directly from MP3 (ID3v2.2/2.3/2.4), FLAC (PICTURE & Vorbis Comment),
 * M4A/MP4/ALAC/AAC (`covr` atom), OGG/OPUS (`METADATA_BLOCK_PICTURE`), and WAV (`id3 ` RIFF chunk).
 */
export function extractEmbeddedArtwork(filePath: string): ExtractedArtwork | null {
  if (!filePath || !fs.existsSync(filePath)) return null;
  try {
    const stat = fs.statSync(filePath);
    if (!stat.isFile() || stat.size < 64) return null;
    const ext = path.extname(filePath).toLowerCase();
    const fd = fs.openSync(filePath, "r");
    try {
      // 1) ID3v2 header (MP3, AAC, AIFF, or ID3-wrapped FLAC)
      const id3Res = extractId3v2PictureFromFd(fd, stat.size);
      if (id3Res.art) return id3Res.art;

      // 2) Format-specific container parsers
      if (ext === ".flac") {
        const flacPic = extractFlacPictureFromFd(fd, stat.size, id3Res.id3EndOffset);
        if (flacPic) return flacPic;
      } else if (ext === ".m4a" || ext === ".mp4" || ext === ".aac") {
        const mp4Pic = extractMp4PictureFromFd(fd, stat.size);
        if (mp4Pic) return mp4Pic;
      } else if (ext === ".ogg" || ext === ".opus") {
        const oggPic = extractOggPictureFromFd(fd, stat.size);
        if (oggPic) return oggPic;
      } else if (ext === ".wav") {
        const wavPic = extractWavPictureFromFd(fd, stat.size);
        if (wavPic) return wavPic;
      } else {
        // Sniff container if extension is unusual (e.g. .webm or misnamed audio)
        const magic = Buffer.alloc(12);
        const mRead = fs.readSync(fd, magic, 0, 12, 0);
        if (mRead >= 4 && magic.toString("ascii", 0, 4) === "fLaC") {
          return extractFlacPictureFromFd(fd, stat.size, 0);
        }
        if (mRead >= 8 && magic.toString("ascii", 4, 8) === "ftyp") {
          return extractMp4PictureFromFd(fd, stat.size);
        }
        if (mRead >= 4 && magic.toString("ascii", 0, 4) === "OggS") {
          return extractOggPictureFromFd(fd, stat.size);
        }
        if (mRead >= 12 && magic.toString("ascii", 0, 4) === "RIFF" && magic.toString("ascii", 8, 12) === "WAVE") {
          return extractWavPictureFromFd(fd, stat.size);
        }
      }
    } finally {
      fs.closeSync(fd);
    }
  } catch {
    // ignore unreadable or corrupted tag headers
  }
  return null;
}

/**
 * Checks for sidecar cover images (`<track>.jpg/png/webp`) or album folder covers
 * (`cover.jpg`, `folder.jpg`, etc. — skipped for generic mixed folders like `Music/Audra` or `Downloads`).
 */
export function findSidecarOrFolderArtwork(filePath: string): ExtractedArtwork | null {
  try {
    const dir = path.dirname(filePath);
    const stem = path.basename(filePath, path.extname(filePath));

    // 1) Exact per-track sidecar image (always safe even in mixed folders!)
    for (const imgExt of IMAGE_EXTS) {
      const candidate = path.join(dir, `${stem}${imgExt}`);
      if (fs.existsSync(candidate)) {
        const st = fs.statSync(candidate);
        if (st.isFile() && st.size >= 128 && st.size <= MAX_META_READ_BYTES) {
          const data = fs.readFileSync(candidate);
          const mime = detectImageMime(data);
          if (mime) return { data, mime };
        }
      }
    }

    // 2) Album folder artwork (skip generic mixed folders so unrelated tracks don't share one cover)
    const folderName = path.basename(dir).trim().toLowerCase();
    if (!GENERIC_FOLDER_NAMES.has(folderName)) {
      let entries: string[];
      try {
        entries = fs.readdirSync(dir);
      } catch {
        entries = [];
      }
      const lowerMap = new Map<string, string>();
      for (const e of entries) lowerMap.set(e.toLowerCase(), e);
      for (const base of FOLDER_COVER_NAMES) {
        for (const imgExt of IMAGE_EXTS) {
          const matched = lowerMap.get(`${base}${imgExt}`);
          if (!matched) continue;
          const full = path.join(dir, matched);
          const st = fs.statSync(full);
          if (st.isFile() && st.size >= 128 && st.size <= MAX_META_READ_BYTES) {
            const data = fs.readFileSync(full);
            const mime = detectImageMime(data);
            if (mime) return { data, mime };
          }
        }
      }
    }
  } catch {
    // ignore fs errors
  }
  return null;
}

// -----------------------------------------------------------------------------
// Fast Header Metadata Scanner (Duration, Tags, Sample Rate, ReplayGain)
// -----------------------------------------------------------------------------

function parseFastId3TextTags(slice: Buffer): { title: string | null; artist: string | null; album: string | null } {
  let title: string | null = null;
  let artist: string | null = null;
  let album: string | null = null;
  if (slice.length < 20 || slice.toString("ascii", 0, 3) !== "ID3") {
    return { title, artist, album };
  }
  const major = slice[3];
  if (major !== 3 && major !== 4) return { title, artist, album };
  const flags = slice[5];
  if ((flags & 0x80) !== 0) return { title, artist, album }; // skip unsync in fast pass

  let pos = 10;
  if ((flags & 0x40) !== 0 && slice.length >= 16) {
    const extSize = major === 4 ? readSyncsafe32(slice, 10) : 4 + slice.readUInt32BE(10);
    if (extSize > 0 && pos + extSize < slice.length) pos += extSize;
  }

  while (pos + 10 < slice.length) {
    if (slice[pos] === 0x00 || !isValidId3FrameId(slice, pos, 4)) break;
    const frameId = slice.toString("ascii", pos, pos + 4);
    const frameSize = major === 4 ? readSyncsafe32(slice, pos + 4) : slice.readUInt32BE(pos + 4);
    pos += 10;
    if (frameSize <= 0 || pos + frameSize > slice.length) break;

    if (frameId === "TIT2" && !title) {
      title = decodeId3Text(slice.subarray(pos, pos + frameSize)) || null;
    } else if ((frameId === "TPE1" || frameId === "TPE2") && !artist) {
      artist = decodeId3Text(slice.subarray(pos, pos + frameSize)) || null;
    } else if (frameId === "TALB" && !album) {
      album = decodeId3Text(slice.subarray(pos, pos + frameSize)) || null;
    }
    pos += frameSize;
  }
  return { title, artist, album };
}

function parseFastFlacTags(slice: Buffer): { title: string | null; artist: string | null; album: string | null } {
  let title: string | null = null;
  let artist: string | null = null;
  let album: string | null = null;
  if (slice.length < 16 || slice.toString("ascii", 0, 4) !== "fLaC") {
    return { title, artist, album };
  }
  let pos = 4;
  while (pos + 4 <= slice.length) {
    const isLast = (slice[pos] & 0x80) !== 0;
    const blockType = slice[pos] & 0x7f;
    const blockLen = (slice[pos + 1] << 16) | (slice[pos + 2] << 8) | slice[pos + 3];
    pos += 4;
    if (pos + blockLen > slice.length) break;
    if (blockType === 4) {
      let cPos = pos;
      if (cPos + 4 <= pos + blockLen) {
        const vendorLen = slice.readUInt32LE(cPos);
        cPos += 4 + vendorLen;
        if (cPos + 4 <= pos + blockLen) {
          const count = slice.readUInt32LE(cPos);
          cPos += 4;
          for (let i = 0; i < count && cPos + 4 <= pos + blockLen; i++) {
            const len = slice.readUInt32LE(cPos);
            cPos += 4;
            if (len <= 0 || cPos + len > pos + blockLen) break;
            if (len < 4096) {
              const kv = slice.toString("utf8", cPos, cPos + len);
              const eq = kv.indexOf("=");
              if (eq > 0) {
                const k = kv.slice(0, eq).toUpperCase();
                const v = kv.slice(eq + 1).trim();
                if (k === "TITLE" && !title && v) title = v;
                else if (k === "ARTIST" && !artist && v) artist = v;
                else if (k === "ALBUM" && !album && v) album = v;
              }
            }
            cPos += len;
          }
        }
      }
      break;
    }
    pos += blockLen;
    if (isLast) break;
  }
  return { title, artist, album };
}

function parseHeaderMetadata(fullPath: string, ext: string, fileSize: number): ParsedAudioMeta {
  let title: string | null = null;
  let artist: string | null = null;
  let album: string | null = null;
  let durationSec = 0;
  let sampleRateHz: number | null = null;
  let bitDepth: number | null = null;
  let bitrateKbps: number | null = null;
  let replayGainTrackDb: number | null = null;
  let replayGainAlbumDb: number | null = null;

  try {
    const fd = fs.openSync(fullPath, "r");
    try {
      const readLen = Math.min(fileSize, 65536);
      const buf = Buffer.alloc(readLen);
      const bytesRead = fs.readSync(fd, buf, 0, readLen, 0);
      const slice = buf.subarray(0, bytesRead);

      // 1) Parse exact duration, sample rate & bit depth for WAV (RIFF) and FLAC (STREAMINFO)
      if (ext === ".wav" && bytesRead >= 44 && slice.toString("ascii", 0, 4) === "RIFF") {
        sampleRateHz = slice.readUInt32LE(24) || null;
        const byteRate = slice.readUInt32LE(28);
        bitDepth = slice.readUInt16LE(34) || null;
        if (byteRate > 0) {
          durationSec = Math.round(Math.max(0, fileSize - 44) / byteRate);
          bitrateKbps = Math.round((byteRate * 8) / 1000);
        }
      } else if (ext === ".flac" && bytesRead >= 42 && slice.toString("ascii", 0, 4) === "fLaC") {
        const b10 = slice[18];
        const b11 = slice[19];
        const b12 = slice[20];
        const sr = (b10 << 12) | (b11 << 4) | (b12 >> 4);
        const bps = (((b12 & 0x01) << 4) | (slice[21] >> 4)) + 1;
        const totalSamplesHigh = slice[21] & 0x0f;
        const totalSamplesLow = slice.readUInt32BE(22);
        const totalSamples = totalSamplesHigh * 4294967296 + totalSamplesLow;
        if (sr > 0) sampleRateHz = sr;
        if (bps >= 8 && bps <= 32) bitDepth = bps;
        if (sr > 0 && totalSamples > 0) {
          durationSec = Math.round(totalSamples / sr);
        }
        const tags = parseFastFlacTags(slice);
        title = tags.title;
        artist = tags.artist;
        album = tags.album;
      } else if (slice.toString("ascii", 0, 3) === "ID3") {
        const tags = parseFastId3TextTags(slice);
        title = tags.title;
        artist = tags.artist;
        album = tags.album;
      }

      // 2) Fallback duration estimate for compressed files (MP3/M4A/OGG/OPUS/AAC)
      if (durationSec <= 0 && fileSize > 0) {
        const estBytesPerSec = ext === ".flac" ? 110000 : ext === ".wav" ? 176400 : 24000;
        durationSec = Math.max(1, Math.round(fileSize / estBytesPerSec));
      }
      if (!bitrateKbps && durationSec > 0 && fileSize > 0) {
        bitrateKbps = Math.max(32, Math.min(9600, Math.round((fileSize * 8) / (durationSec * 1000))));
      }

      // 3) Scan ASCII/UTF-8 header bytes for ReplayGain Vorbis/ID3/iTunes tags
      const ascii = slice.toString("latin1");
      const trackMatch = /REPLAYGAIN_TRACK_GAIN[\x00=\s:]*([+-]?\d+(?:\.\d+)?)\s*dB?/i.exec(ascii);
      if (trackMatch) {
        const parsed = Number.parseFloat(trackMatch[1]);
        if (Number.isFinite(parsed)) replayGainTrackDb = parsed;
      }
      const albumMatch = /REPLAYGAIN_ALBUM_GAIN[\x00=\s:]*([+-]?\d+(?:\.\d+)?)\s*dB?/i.exec(ascii);
      if (albumMatch) {
        const parsed = Number.parseFloat(albumMatch[1]);
        if (Number.isFinite(parsed)) replayGainAlbumDb = parsed;
      }
    } finally {
      fs.closeSync(fd);
    }
  } catch {
    // ignore unreadable header
  }

  return {
    title,
    artist,
    album,
    durationSec,
    sampleRateHz,
    bitDepth,
    bitrateKbps,
    replayGainTrackDb,
    replayGainAlbumDb,
  };
}

export function scanLocalAudioFolder(
  folderPath: string,
  options: LocalScanOptions = {},
  maxFiles = 1500,
  artworkBaseUrl = ""
): DesktopTrack[] {
  const results: DesktopTrack[] = [];
  if (!folderPath || !fs.existsSync(folderPath)) return results;

  const filterNonMusic = options.filterNonMusicAudio ?? true;
  const ignoreShortSec = Math.max(0, options.ignoreShortAudioSec ?? 0);
  const skipNomedia = options.skipNomediaFolders ?? true;

  const walk = (dir: string) => {
    if (results.length >= maxFiles) return;
    if (skipNomedia && dir !== folderPath && fs.existsSync(path.join(dir, ".nomedia"))) {
      return;
    }
    if (filterNonMusic && dir !== folderPath && NON_MUSIC_PATH_REGEX.test(dir)) {
      return;
    }
    let entries: fs.Dirent[];
    try {
      entries = fs.readdirSync(dir, { withFileTypes: true });
    } catch {
      return;
    }
    for (const entry of entries) {
      if (results.length >= maxFiles) break;
      const fullPath = path.join(dir, entry.name);
      if (entry.isDirectory()) {
        if (!entry.name.startsWith(".")) walk(fullPath);
        continue;
      }
      const ext = path.extname(entry.name).toLowerCase();
      if (!AUDIO_EXTS.has(ext)) continue;
      if (filterNonMusic && NON_MUSIC_FILE_REGEX.test(entry.name)) continue;

      let fileSize = 0;
      let mtimeMs = 0;
      try {
        const st = fs.statSync(fullPath);
        fileSize = st.size;
        mtimeMs = st.mtimeMs;
      } catch {
        continue;
      }
      if (fileSize < 1024) continue;

      const meta = parseHeaderMetadata(fullPath, ext, fileSize);
      if (ignoreShortSec > 0 && meta.durationSec > 0 && meta.durationSec < ignoreShortSec) {
        continue;
      }

      const stem = path.basename(entry.name, ext).replace(/_/g, " ").trim();
      const dashIdx = stem.indexOf(" - ");
      const folderName = path.basename(path.dirname(fullPath)) || "Local Library";
      const fallbackArtist = dashIdx > 0 ? stem.slice(0, dashIdx).trim() : folderName;
      const fallbackTitle = dashIdx > 0 ? stem.slice(dashIdx + 3).trim() : stem;

      const title = meta.title || fallbackTitle || entry.name;
      const artist = meta.artist || fallbackArtist || "Local Artist";
      const album = meta.album || folderName;
      const codec = ext.replace(".", "").toUpperCase();
      const isHiRes = ext === ".flac" || ext === ".wav";
      const id = "loc_" + crypto.createHash("sha1").update(fullPath).digest("hex").slice(0, 12);

      const srLabel = meta.sampleRateHz ? `${(meta.sampleRateHz / 1000).toFixed(1)} kHz` : "";
      const bitLabel = meta.bitDepth ? `${meta.bitDepth}-bit` : "";
      const codecParts = [codec];
      if (bitLabel && srLabel) codecParts.push(`${bitLabel}/${srLabel}`);
      else if (srLabel) codecParts.push(srLabel);
      else if (isHiRes) codecParts.push("Lossless");
      else if (meta.bitrateKbps) codecParts.push(`${meta.bitrateKbps}k`);

      let artworkUrl: string | null = null;
      if (artworkBaseUrl) {
        const params = new URLSearchParams({
          path: fullPath,
          title,
          artist,
          v: `${Math.round(mtimeMs)}_${fileSize}`,
        });
        artworkUrl = `${artworkBaseUrl}/local-art?${params.toString()}`;
      }

      results.push({
        id,
        title,
        artist,
        album,
        durationSec: meta.durationSec,
        source: "LOCAL",
        localPath: fullPath,
        youtubeVideoId: null,
        artworkUrl,
        codecLabel: codecParts.join(" · "),
        bitrateKbps: meta.bitrateKbps || undefined,
        sampleRateHz: meta.sampleRateHz || undefined,
        isHiRes,
        replayGainTrackDb: meta.replayGainTrackDb,
        replayGainAlbumDb: meta.replayGainAlbumDb,
      });
    }
  };

  walk(folderPath);
  return results;
}
