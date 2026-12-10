const { parseBuffer } = require("music-metadata");
const path = require("path");

const SUPPORTED_LANGUAGES = [
  "Hindi",
  "Punjabi",
  "English",
  "Marathi",
  "Gujarati",
  "Tamil",
  "Telugu",
  "Malayalam",
  "Kannada",
  "Haryanvi",
  "Rajasthani",
  "Bengali",
];

function detectLanguage(hints = []) {
  const combined = hints.filter(Boolean).join(" ").toLowerCase();
  for (const lang of SUPPORTED_LANGUAGES) {
    if (combined.includes(lang.toLowerCase())) {
      return lang;
    }
  }
  const raw = hints.filter(Boolean).join(" ");
  if (/[\u0900-\u097F]/.test(raw)) return "Hindi";
  if (/[\u0A00-\u0A7F]/.test(raw)) return "Punjabi";
  if (/[\u0A80-\u0AFF]/.test(raw)) return "Gujarati";
  if (/[\u0B80-\u0BFF]/.test(raw)) return "Tamil";
  if (/[\u0C00-\u0C7F]/.test(raw)) return "Telugu";
  if (/[\u0C80-\u0CFF]/.test(raw)) return "Kannada";
  if (/[\u0D00-\u0D7F]/.test(raw)) return "Malayalam";
  if (/[\u0980-\u09FF]/.test(raw)) return "Bengali";
  return "Other";
}

function parseFilenameFallback(fileName) {
  const ext = path.extname(fileName).replace(".", "").toLowerCase();
  const base = path.basename(fileName, path.extname(fileName)).trim();
  const parts = base.split(" - ").map((s) => s.trim()).filter(Boolean);
  let artist = "Unknown Artist";
  let title = base || "Untitled Track";
  if (parts.length >= 2) {
    if (/^\d+$/.test(parts[0])) {
      title = parts.slice(1).join(" - ");
    } else {
      artist = parts[0];
      title = parts.slice(1).join(" - ");
    }
  }
  return { title, artist, format: ext || "mp3" };
}

async function extractMetadataFromBuffer(buffer, fileName, folderNames = [], fileInfo = {}) {
  const fallback = parseFilenameFallback(fileName);
  try {
    const fileInfoObj = {
      path: fileName,
      mimeType: fileInfo.mimeType || undefined,
      size: fileInfo.size > 0 ? fileInfo.size : buffer.length,
    };
    const parsed = await parseBuffer(buffer, fileInfoObj);
    const common = parsed.common || {};
    const format = parsed.format || {};

    const title = (common.title && common.title.trim()) || fallback.title;
    const artist =
      (common.artist && common.artist.trim()) ||
      (Array.isArray(common.artists) && common.artists.join(", ").trim()) ||
      fallback.artist;
    const album = (common.album && common.album.trim()) || "Single";
    const genre =
      (Array.isArray(common.genre) && common.genre[0] && common.genre[0].trim()) ||
      "Music";
    const releaseYear = Number.isInteger(common.year) ? common.year : 0;
    const durationMs = format.duration ? Math.round(format.duration * 1000) : 0;
    const language = detectLanguage([
      common.language,
      genre,
      album,
      title,
      artist,
      ...folderNames,
    ]);

    const status = common.title && common.artist ? "verified" : "auto";
    const pic = Array.isArray(common.picture) && common.picture.length > 0 ? common.picture[0] : null;

    return {
      title: title.slice(0, 200),
      artist: artist.slice(0, 200),
      album: album.slice(0, 200),
      genre: genre.slice(0, 80),
      language: language.slice(0, 60),
      releaseYear,
      durationMs,
      fileFormat: fallback.format.slice(0, 20),
      metadataStatus: status,
      hasEmbeddedArtwork: Boolean(pic && pic.data && pic.data.length > 0),
    };
  } catch (_err) {
    return {
      title: fallback.title.slice(0, 200),
      artist: fallback.artist.slice(0, 200),
      album: "Single",
      genre: "Music",
      language: detectLanguage([fileName, ...folderNames]),
      releaseYear: 0,
      durationMs: 0,
      fileFormat: fallback.format.slice(0, 20),
      metadataStatus: "needs_review",
      hasEmbeddedArtwork: false,
    };
  }
}

async function extractArtworkFromBuffer(buffer, fileName = "track.mp3", fileInfo = {}) {
  try {
    const parsed = await parseBuffer(buffer, {
      path: fileName,
      mimeType: fileInfo.mimeType || undefined,
      size: fileInfo.size > 0 ? fileInfo.size : buffer.length,
    });
    const pic = Array.isArray(parsed?.common?.picture) ? parsed.common.picture[0] : null;
    if (!pic || !pic.data || pic.data.length === 0) return null;
    return {
      buffer: Buffer.from(pic.data),
      mimeType: pic.format || "image/jpeg",
    };
  } catch {
    return null;
  }
}

module.exports = {
  extractMetadataFromBuffer,
  extractArtworkFromBuffer,
  parseFilenameFallback,
  detectLanguage,
  SUPPORTED_LANGUAGES,
};
