// Lightweight live localization & offline lyrics romanizer (Korean Hangul, Japanese Kana, Cyrillic)
// Shared across Audra Desktop so Language and Auto-romanize work instantaneously with zero external deps.

export type SupportedLanguage = "English" | "Filipino" | "Español" | "日本語" | "한국어";

const DICT: Record<SupportedLanguage, Record<string, string>> = {
  English: {
    home: "Home",
    explore: "Explore",
    searchPlaceholder: "What do you want to play?",
    yourLibrary: "Your Library",
    likedSongs: "Liked Songs",
    localMusic: "Local Music",
    downloads: "Downloads",
    cachedSongs: "Cached Songs",
    settings: "Settings",
    editProfile: "Edit profile",
    nowPlaying: "Now Playing",
    upNext: "Up Next",
    queue: "Queue",
    lyrics: "Lyrics",
    devices: "Devices",
    account: "Account",
    playback: "Playback",
    content: "Content Preferences",
    appearance: "Appearance",
    performance: "Performance",
    storage: "Storage",
    yourData: "Your data",
    misc: "Miscellaneous",
    diagnostics: "Diagnostics",
    language: "Language",
    about: "About Audra",
    recap: "Audra Recap",
    sleepTimer: "Sleep Timer",
    equalizer: "Equalizer",
    clearSearch: "Clear search",
    saveChanges: "Save changes",
    cancel: "Cancel",
    signOut: "Sign out",
    signInGoogle: "Continue with Google",
    searchSettings: "Search settings, theme, crossfade, EQ…",
  },
  Filipino: {
    home: "Tahanan",
    explore: "Tuklasin",
    searchPlaceholder: "Ano ang gusto mong patugtugin?",
    yourLibrary: "Iyong Library",
    likedSongs: "Mga Gustong Kanta",
    localMusic: "Lokal na Musika",
    downloads: "Mga Download",
    cachedSongs: "Naka-cache na Kanta",
    settings: "Mga Setting",
    editProfile: "I-edit ang profile",
    nowPlaying: "Tumutugtog Ngayon",
    upNext: "Susunod",
    queue: "Pila",
    lyrics: "Liriko",
    devices: "Mga Device",
    account: "Account",
    playback: "Pag-play",
    content: "Mga Nilalaman",
    appearance: "Hitsura",
    performance: "Bilis at Lakas",
    storage: "Imbakan",
    yourData: "Iyong Datos",
    misc: "Iba Pa",
    diagnostics: "Diagnostics",
    language: "Wika",
    about: "Tungkol sa Audra",
    recap: "Audra Recap",
    sleepTimer: "Sleep Timer",
    equalizer: "Equalizer",
    clearSearch: "Burahin ang hanap",
    saveChanges: "I-save",
    cancel: "Kanselahin",
    signOut: "Mag-sign out",
    signInGoogle: "Magpatuloy gamit ang Google",
    searchSettings: "Maghanap sa settings, tema, EQ…",
  },
  Español: {
    home: "Inicio",
    explore: "Explorar",
    searchPlaceholder: "¿Qué quieres escuchar?",
    yourLibrary: "Tu biblioteca",
    likedSongs: "Canciones que te gustan",
    localMusic: "Música local",
    downloads: "Descargas",
    cachedSongs: "Canciones en caché",
    settings: "Ajustes",
    editProfile: "Editar perfil",
    nowPlaying: "Reproduciendo",
    upNext: "A continuación",
    queue: "Cola",
    lyrics: "Letras",
    devices: "Dispositivos",
    account: "Cuenta",
    playback: "Reproducción",
    content: "Preferencias de contenido",
    appearance: "Apariencia",
    performance: "Rendimiento",
    storage: "Almacenamiento",
    yourData: "Tus datos",
    misc: "Varios",
    diagnostics: "Diagnóstico",
    language: "Idioma",
    about: "Acerca de Audra",
    recap: "Resumen Audra",
    sleepTimer: "Temporizador",
    equalizer: "Ecualizador",
    clearSearch: "Borrar búsqueda",
    saveChanges: "Guardar cambios",
    cancel: "Cancelar",
    signOut: "Cerrar sesión",
    signInGoogle: "Continuar con Google",
    searchSettings: "Buscar ajustes, tema, ecualizador…",
  },
  日本語: {
    home: "ホーム",
    explore: "探索",
    searchPlaceholder: "何を再生しますか？",
    yourLibrary: "マイライブラリ",
    likedSongs: "お気に入りの曲",
    localMusic: "ローカル音楽",
    downloads: "ダウンロード",
    cachedSongs: "キャッシュ済み",
    settings: "設定",
    editProfile: "プロフィール編集",
    nowPlaying: "再生中",
    upNext: "次に再生",
    queue: "キュー",
    lyrics: "歌詞",
    devices: "デバイス",
    account: "アカウント",
    playback: "再生",
    content: "コンテンツ設定",
    appearance: "外観",
    performance: "パフォーマンス",
    storage: "ストレージ",
    yourData: "データ管理",
    misc: "その他",
    diagnostics: "診断",
    language: "言語",
    about: "Audra について",
    recap: "Audra リキャップ",
    sleepTimer: "スリープタイマー",
    equalizer: "イコライザー",
    clearSearch: "検索をクリア",
    saveChanges: "変更を保存",
    cancel: "キャンセル",
    signOut: "ログアウト",
    signInGoogle: "Google で続行",
    searchSettings: "設定、テーマ、イコライザーを検索…",
  },
  한국어: {
    home: "홈",
    explore: "둘러보기",
    searchPlaceholder: "어떤 음악을 듣고 싶으세요?",
    yourLibrary: "내 라이브러리",
    likedSongs: "좋아요 표시한 곡",
    localMusic: "로컬 음악",
    downloads: "다운로드",
    cachedSongs: "캐시된 곡",
    settings: "설정",
    editProfile: "프로필 편집",
    nowPlaying: "지금 재생 중",
    upNext: "다음 재생",
    queue: "재생목록",
    lyrics: "가사",
    devices: "기기",
    account: "계정",
    playback: "재생",
    content: "콘텐츠 환경설정",
    appearance: "화면 및 테마",
    performance: "성능",
    storage: "저장공간",
    yourData: "내 데이터",
    misc: "기타",
    diagnostics: "진단",
    language: "언어",
    about: "Audra 정보",
    recap: "Audra 리캡",
    sleepTimer: "취침 타이머",
    equalizer: "이퀄라이저",
    clearSearch: "검색 지우기",
    saveChanges: "변경사항 저장",
    cancel: "취소",
    signOut: "로그아웃",
    signInGoogle: "Google로 계속하기",
    searchSettings: "설정, 테마, 이퀄라이저 검색…",
  },
};

export function tr(language: string, key: string): string {
  const lang = (language in DICT ? language : "English") as SupportedLanguage;
  return DICT[lang][key] || DICT.English[key] || key;
}

// ─── Offline Lyrics Romanizer (Korean Hangul, Japanese Hiragana/Katakana, Cyrillic) ───

const HANGUL_INITIALS = [
  "g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h",
];
const HANGUL_VOWELS = [
  "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i",
];
const HANGUL_FINALS = [
  "", "k", "k", "k", "n", "n", "n", "t", "l", "k", "m", "p", "l", "l", "p", "l", "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t",
];

const KANA_MAP: Record<string, string> = {
  あ:"a",い:"i",う:"u",え:"e",お:"o",か:"ka",き:"ki",く:"ku",け:"ke",こ:"ko",
  さ:"sa",し:"shi",す:"su",せ:"se",そ:"so",た:"ta",ち:"chi",つ:"tsu",て:"te",と:"to",
  な:"na",に:"ni",ぬ:"nu",ね:"ne",の:"no",は:"ha",ひ:"hi",ふ:"fu",へ:"he",ほ:"ho",
  ま:"ma",み:"mi",む:"mu",め:"me",も:"mo",や:"ya",ゆ:"yu",よ:"yo",
  ら:"ra",り:"ri",る:"ru",れ:"re",ろ:"ro",わ:"wa",を:"wo",ん:"n",
  が:"ga",ぎ:"gi",ぐ:"gu",げ:"ge",ご:"go",ざ:"za",じ:"ji",ず:"zu",ぜ:"ze",ぞ:"zo",
  だ:"da",ぢ:"ji",づ:"zu",de:"de",で:"de",ど:"do",ば:"ba",び:"bi",ぶ:"bu",べ:"be",ぼ:"bo",
  ぱ:"pa",ぴ:"pi",ぷ:"pu",ぺ:"pe",ぽ:"po",ぁ:"a",ぃ:"i",ぅ:"u",ぇ:"e",ぉ:"o",ゃ:"ya",ゅ:"yu",ょ:"yo",
  きゃ:"kya",きゅ:"kyu",きょ:"kyo",しゃ:"sha",しゅ:"shu",しょ:"sho",ちゃ:"cha",ちゅ:"chu",ちょ:"cho",
  にゃ:"nya",にゅ:"nyu",にょ:"nyo",ひゃ:"hya",ひゅ:"hyu",ひょ:"hyo",みゃ:"mya",みゅ:"myu",みょ:"myo",
  りゃ:"rya",りゅ:"ryu",りょ:"ryo",ぎゃ:"gya",ぎゅ:"gyu",ぎょ:"gyo",じゃ:"ja",じゅ:"ju",じょ:"jo",
  びゃ:"bya",びゅ:"byu",びょ:"byo",ぴゃ:"pya",ぴゅ:"pyu",ぴょ:"pyo",
  ー:"-",
};

const CYRILLIC_MAP: Record<string, string> = {
  а:"a",б:"b",в:"v",г:"g",д:"d",е:"e",ё:"yo",ж:"zh",з:"z",и:"i",й:"y",к:"k",л:"l",м:"m",
  н:"n",о:"o",п:"p",р:"r",с:"s",т:"t",у:"u",ф:"f",х:"kh",ц:"ts",ч:"ch",ш:"sh",щ:"shch",
  ъ:"",ы:"y",ь:"",э:"e",ю:"yu",я:"ya",
};

export function needsRomanization(text: string): boolean {
  return /[\uAC00-\uD7A3\u3040-\u30FF\u0400-\u04FF]/.test(text);
}

export function romanizeLyricsLine(input: string): string {
  if (!input || !needsRomanization(input)) return "";
  // Normalize Katakana to Hiragana first
  const normalized = input.replace(/[\u30A1-\u30F6]/g, (ch) =>
    String.fromCharCode(ch.charCodeAt(0) - 0x60)
  );
  let out = "";
  for (let i = 0; i < normalized.length; i++) {
    const code = normalized.charCodeAt(i);
    // Korean Hangul syllable decomposition
    if (code >= 0xac00 && code <= 0xd7a3) {
      const idx = code - 0xac00;
      const ini = Math.floor(idx / 588);
      const vow = Math.floor((idx % 588) / 28);
      const fin = idx % 28;
      out += HANGUL_INITIALS[ini] + HANGUL_VOWELS[vow] + HANGUL_FINALS[fin];
      continue;
    }
    // Japanese small tsu gemination
    if (normalized[i] === "っ" && i + 1 < normalized.length) {
      const nextRom = KANA_MAP[normalized.slice(i + 1, i + 3)] || KANA_MAP[normalized[i + 1]];
      if (nextRom && nextRom[0]) out += nextRom[0];
      continue;
    }
    // Two-char kana digraphs
    const pair = normalized.slice(i, i + 2);
    if (pair.length === 2 && KANA_MAP[pair]) {
      out += KANA_MAP[pair];
      i++;
      continue;
    }
    const ch = normalized[i];
    if (KANA_MAP[ch] !== undefined) {
      out += KANA_MAP[ch];
      continue;
    }
    const lower = ch.toLowerCase();
    if (CYRILLIC_MAP[lower] !== undefined) {
      const mapped = CYRILLIC_MAP[lower];
      out += ch !== lower && mapped ? mapped[0].toUpperCase() + mapped.slice(1) : mapped;
      continue;
    }
    out += ch;
  }
  return out.replace(/\s+/g, " ").trim();
}

// ─── Genre Inference for Audra Recap ("Work out genres") ───

const GENRE_RULES: Array<{ genre: string; keywords: RegExp }> = [
  { genre: "OPM / Filipino Pop", keywords: /ben&ben|cup of joe|iv of spades|december avenue|moira|arthur nery|zack tabudlo|sb19|bini|parokya|eraserheads|silent sanctuary|tj monterde|kyle raphael|rob deniel|earl agustin|maki|juan karlos|dionela|hev abi|flow g|al james|gloc-9|cueshe|sugarfree|up dharma/i },
  { genre: "K-Pop", keywords: /bts|blackpink|newjeans|twice|stray kids|seventeen|aespa|ive|le sserafim|exo|red velvet|jungkook|jimin|rose|lisa|iu|day6|bigbang|enhypen|txt|illit|babymonster|[\uAC00-\uD7A3]/i },
  { genre: "J-Pop / Anime", keywords: /yoasobi|ado|kenshi yonezu|official hige|radwimps|lisa|fujii kaze|mrs\. green|king gnu|vaundy|aimer|one ok rock|eve|zutomayo|[\u3040-\u30FF]/i },
  { genre: "R&B & Soul", keywords: /weeknd|sza|frank ocean|daniel caesar|giveon|brent faiyaz|summer walker|khalid|h\.e\.r\.|bruno mars|alicia keys|john legend|usher|chris brown|keshi|joji|lany|lauv/i },
  { genre: "Hip-Hop & Rap", keywords: /drake|kendrick|travis scott|kanye|eminem|j\. cole|metro boomin|future|21 savage|playboi carti|tyler, the creator|post malone|lil |nicki minaj|doja cat|snoop|jay-z/i },
  { genre: "Rock & Alternative", keywords: /linkin park|coldplay|paramore|green day|my chemical romance|arctic monkeys|radiohead|nirvana|queen|oasis|maroon 5|imagine dragons|simple plan|fall out boy|one direction|the 1975|twenty one pilots/i },
  { genre: "Electronic & Dance", keywords: /calvin harris|david guetta|martin garrix|avicii|marshmello|skrillex|daft punk|fred again|illenium|zedd|kygo|chainsmokers|alan walker|tiesto|house|remix|edm/i },
  { genre: "Acoustic & Ballad", keywords: /ed sheeran|adele|sam smith|lewis capaldi|james arthur|calum scott|jamie miller|john mayer|taylor swift|olivia rodrigo|billie eilish|gracie abrams|laufey|acoustic|ballad/i },
];

export function inferGenresFromTracks(tracks: Array<{ title: string; artist: string; album?: string }>): Array<{ genre: string; count: number; pct: number }> {
  const counts = new Map<string, number>();
  for (const t of tracks) {
    const hay = `${t.artist} ${t.title} ${t.album || ""}`;
    let matched = false;
    for (const rule of GENRE_RULES) {
      if (rule.keywords.test(hay)) {
        counts.set(rule.genre, (counts.get(rule.genre) || 0) + 1);
        matched = true;
        break;
      }
    }
    if (!matched) {
      counts.set("Pop & Contemporary", (counts.get("Pop & Contemporary") || 0) + 1);
    }
  }
  const total = Math.max(1, tracks.length);
  return Array.from(counts.entries())
    .sort((a, b) => b[1] - a[1])
    .slice(0, 6)
    .map(([genre, count]) => ({ genre, count, pct: Math.round((count / total) * 100) }));
}
