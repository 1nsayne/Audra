/**
 * Build-time helper: reads AUDRA_GOOGLE_CLIENT_ID & AUDRA_GOOGLE_CLIENT_SECRET
 * from process.env or local desktop/.env (both gitignored) and writes
 * dist-electron/oauthDefaults.js (also gitignored) so packaged Windows builds
 * work out-of-the-box for 1-click browser Google Sign-In without committing secrets.
 */
const fs = require("node:fs");
const path = require("node:path");

const rootDir = path.join(__dirname, "..");
const envPath = path.join(rootDir, ".env");
const outPath = path.join(rootDir, "dist-electron", "oauthDefaults.js");

function parseEnvFile(filePath) {
  const map = {};
  if (!fs.existsSync(filePath)) return map;
  const lines = fs.readFileSync(filePath, "utf8").split(/\r?\n/);
  for (const raw of lines) {
    const line = raw.trim();
    if (!line || line.startsWith("#")) continue;
    const eq = line.indexOf("=");
    if (eq <= 0) continue;
    const k = line.slice(0, eq).trim();
    let v = line.slice(eq + 1).trim();
    if ((v.startsWith('"') && v.endsWith('"')) || (v.startsWith("'") && v.endsWith("'"))) {
      v = v.slice(1, -1);
    }
    if (k) map[k] = v;
  }
  return map;
}

const fileEnv = parseEnvFile(envPath);
const clientId = (
  process.env.AUDRA_GOOGLE_CLIENT_ID ||
  process.env.GOOGLE_CLIENT_ID ||
  fileEnv.AUDRA_GOOGLE_CLIENT_ID ||
  fileEnv.GOOGLE_CLIENT_ID ||
  ""
).trim();
const clientSecret = (
  process.env.AUDRA_GOOGLE_CLIENT_SECRET ||
  process.env.GOOGLE_CLIENT_SECRET ||
  fileEnv.AUDRA_GOOGLE_CLIENT_SECRET ||
  fileEnv.GOOGLE_CLIENT_SECRET ||
  ""
).trim();

fs.mkdirSync(path.dirname(outPath), { recursive: true });
const payload = `// Auto-generated at build time (gitignored)\nmodule.exports = ${JSON.stringify({
  clientId,
  clientSecret,
})};\n`;
fs.writeFileSync(outPath, payload, "utf8");
console.log(
  clientId
    ? "[audra-build] Embedded Google Desktop OAuth defaults into dist-electron/oauthDefaults.js"
    : "[audra-build] No Google OAuth env found; users can import client_secret_*.json in Settings"
);
