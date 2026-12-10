require("dotenv").config();
const express = require("express");
const helmet = require("helmet");
const cors = require("cors");
const rateLimit = require("express-rate-limit");
const admin = require("firebase-admin");
const { initFirebaseAdmin, requireFirebaseAuth, requireAdminRole } = require("./authMiddleware");
const { runIncrementalSync, extractDriveFolderId } = require("./driveSync");
const { getAudioDeliveryProvider } = require("./audioDelivery");

const VALID_ID_REGEX = /^[a-zA-Z0-9_\-]{1,128}$/;

function createCorsMiddleware() {
  const allowedOrigins = (process.env.ALLOWED_ORIGINS || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);

  return cors({
    origin(origin, callback) {
      // Native mobile HTTP clients (OkHttp/ExoPlayer/Retrofit) send no Origin header
      if (!origin) return callback(null, true);
      if (allowedOrigins.includes(origin)) return callback(null, true);
      return callback(null, false);
    },
    methods: ["GET", "POST", "PATCH"],
    allowedHeaders: ["Authorization", "Content-Type", "Range"],
    exposedHeaders: ["Content-Range", "Accept-Ranges", "Content-Length", "Content-Type"],
  });
}

function getHealthPayload() {
  let driveFolderConfigured = false;
  try {
    driveFolderConfigured = Boolean(extractDriveFolderId(process.env.DRIVE_MUSIC_FOLDER_ID));
  } catch {
    driveFolderConfigured = false;
  }
  return {
    status: "ok",
    service: "zing-music-backend",
    timestamp: new Date().toISOString(),
    deliveryMode: process.env.AUDIO_DELIVERY_MODE === "cdn" ? "cdn" : "drive",
    driveFolderConfigured,
    driveCredentialsConfigured: Boolean(
      (process.env.GOOGLE_SERVICE_ACCOUNT_JSON_BASE64 || "").trim() ||
        (process.env.GOOGLE_APPLICATION_CREDENTIALS || "").trim()
    ),
  };
}

function createApp(deps = {}) {
  const getFirebase = deps.initFirebaseAdmin || initFirebaseAdmin;
  const syncRunner = deps.runIncrementalSync || runIncrementalSync;
  const deliveryProviderFactory = deps.getAudioDeliveryProvider || getAudioDeliveryProvider;
  const authMiddleware = deps.requireFirebaseAuth || requireFirebaseAuth;
  const adminMiddleware = deps.requireAdminRole || requireAdminRole;

  const app = express();
  app.set("trust proxy", 1);
  app.use(helmet());
  app.use(createCorsMiddleware());
  app.use(express.json({ limit: "256kb" }));

  const apiLimiter = rateLimit({
    windowMs: 60 * 1000,
    max: 180,
    standardHeaders: true,
    legacyHeaders: false,
  });
  app.use("/api/", apiLimiter);

  // Public liveness & readiness health endpoints (no secret values exposed)
  app.get("/health", (_req, res) => {
    res.json(getHealthPayload());
  });
  app.get("/api/health", (_req, res) => {
    res.json(getHealthPayload());
  });

  // Paginated music catalog listing (primary /api/music and /api/catalog alias)
  const toTimestampMillis = (value) => {
    if (!value) return 0;
    if (typeof value.toMillis === "function") return value.toMillis();
    if (typeof value._seconds === "number") return value._seconds * 1000;
    if (typeof value.seconds === "number") return value.seconds * 1000;
    if (typeof value === "number") return value;
    const parsed = Date.parse(String(value));
    return Number.isNaN(parsed) ? 0 : parsed;
  };

  const listMusicHandler = async (req, res) => {
    try {
      const { db } = getFirebase();
      const parsedLimit = parseInt(String(req.query.limit || "30"), 10);
      const limit = Number.isNaN(parsedLimit) ? 30 : Math.min(Math.max(parsedLimit, 1), 100);
      const language = req.query.language ? String(req.query.language).trim().slice(0, 60) : null;
      const genre = req.query.genre ? String(req.query.genre).trim().slice(0, 80) : null;
      const q = req.query.q ? String(req.query.q).trim().toLowerCase().slice(0, 100) : null;
      const cursor = req.query.cursor ? String(req.query.cursor).trim() : null;

      if (cursor && !VALID_ID_REGEX.test(cursor)) {
        return res.status(400).json({ error: "Invalid pagination cursor" });
      }

      // Single-field equality query requires zero composite Firestore indexes.
      const snap = await db
        .collection("songs")
        .where("availabilityStatus", "==", "available")
        .get();

      let items = snap.docs.map((doc) => ({ id: doc.id, ...doc.data() }));

      if (language) {
        const targetLang = language.toLowerCase();
        items = items.filter(
          (item) => String(item.language || "").trim().toLowerCase() === targetLang
        );
      }
      if (genre) {
        const targetGenre = genre.toLowerCase();
        items = items.filter(
          (item) => String(item.genre || "").trim().toLowerCase() === targetGenre
        );
      }
      if (q) {
        items = items.filter((item) =>
          [item.title, item.artist, item.album, item.genre, item.language]
            .filter(Boolean)
            .some((field) => String(field).toLowerCase().includes(q))
        );
      }

      items.sort((a, b) => {
        const diff = toTimestampMillis(b.createdAt) - toTimestampMillis(a.createdAt);
        if (diff !== 0) return diff;
        return String(a.id).localeCompare(String(b.id));
      });

      let startIndex = 0;
      if (cursor) {
        const cursorIdx = items.findIndex((item) => item.id === cursor);
        if (cursorIdx >= 0) {
          startIndex = cursorIdx + 1;
        }
      }

      const pagedItems = items.slice(startIndex, startIndex + limit);
      const hasMore = startIndex + limit < items.length;
      const nextCursor =
        hasMore && pagedItems.length > 0 ? pagedItems[pagedItems.length - 1].id : null;

      return res.json({ items: pagedItems, nextCursor });
    } catch (err) {
      console.error("Catalog query failed:", err?.message || err);
      return res.status(500).json({ error: "Failed to load catalog" });
    }
  };
  app.get("/api/music", authMiddleware, listMusicHandler);
  app.get("/api/catalog", authMiddleware, listMusicHandler);

  // Single track metadata
  app.get("/api/music/:songId", authMiddleware, async (req, res) => {
    try {
      const { songId } = req.params;
      if (!VALID_ID_REGEX.test(songId)) {
        return res.status(400).json({ error: "Invalid song identifier" });
      }
      const { db } = getFirebase();
      const songSnap = await db.collection("songs").doc(songId).get();
      if (!songSnap.exists) {
        return res.status(404).json({ error: "Song not found" });
      }
      const song = songSnap.data();
      if (song.availabilityStatus !== "available") {
        return res.status(403).json({ error: "Song is currently unavailable" });
      }
      return res.json({ id: songSnap.id, ...song });
    } catch (err) {
      return res.status(500).json({ error: "Failed to load track metadata" });
    }
  });

  // Authorized full-track streaming with HTTP Range support
  const streamMusicHandler = async (req, res) => {
    try {
      const { songId } = req.params;
      if (!VALID_ID_REGEX.test(songId)) {
        return res.status(400).json({ error: "Invalid song identifier" });
      }
      const { db } = getFirebase();
      const songSnap = await db.collection("songs").doc(songId).get();
      if (!songSnap.exists) {
        return res.status(404).json({ error: "Song not found" });
      }
      const song = songSnap.data();
      if (song.availabilityStatus !== "available") {
        return res.status(403).json({ error: "Song is currently unavailable" });
      }

      if (!req.headers.range || req.headers.range.startsWith("bytes=0-")) {
        songSnap.ref
          .update({
            playCount: admin.firestore.FieldValue.increment(1),
            trendingScore: admin.firestore.FieldValue.increment(1),
          })
          .catch(() => {});
      }

      const provider = deliveryProviderFactory();
      return await provider.streamAudio({
        song,
        rangeHeader: req.headers.range,
        res,
        asDownload: false,
      });
    } catch (err) {
      if (!res.headersSent) {
        const code = err?.code || err?.response?.status;
        if (code === 404) return res.status(404).json({ error: "Audio file not found in Drive" });
        if (code === 429) return res.status(429).json({ error: "Google Drive rate limit reached. Try again shortly." });
        if (code === 403) return res.status(503).json({ error: "Drive storage access error. Check service account permissions." });
        return res.status(502).json({ error: "Audio stream temporarily unavailable" });
      }
      return res.end();
    }
  };
  app.get("/api/music/:songId/stream", authMiddleware, streamMusicHandler);
  app.get("/api/stream/:songId", authMiddleware, streamMusicHandler);

  // Authorized offline download endpoint (supports HTTP Range for resumable downloads)
  const downloadMusicHandler = async (req, res) => {
    try {
      const { songId } = req.params;
      if (!VALID_ID_REGEX.test(songId)) {
        return res.status(400).json({ error: "Invalid song identifier" });
      }
      const { db } = getFirebase();
      const songSnap = await db.collection("songs").doc(songId).get();
      if (!songSnap.exists) {
        return res.status(404).json({ error: "Song not found" });
      }
      const song = songSnap.data();
      if (song.availabilityStatus !== "available" || song.downloadAllowed === false) {
        return res.status(403).json({ error: "Offline download is not permitted for this track" });
      }
      const provider = deliveryProviderFactory();
      return await provider.streamAudio({
        song,
        rangeHeader: req.headers.range || null,
        res,
        asDownload: true,
      });
    } catch (err) {
      if (!res.headersSent) {
        const code = err?.code || err?.response?.status;
        if (code === 404) return res.status(404).json({ error: "Audio file not found in Drive" });
        if (code === 429) return res.status(429).json({ error: "Google Drive rate limit reached" });
        return res.status(502).json({ error: "Download temporarily unavailable" });
      }
      return res.end();
    }
  };
  app.get("/api/music/:songId/download", authMiddleware, downloadMusicHandler);
  app.get("/api/download/:songId", authMiddleware, downloadMusicHandler);

  // Synchronized lyrics endpoint
  const lyricsMusicHandler = async (req, res) => {
    try {
      const { songId } = req.params;
      if (!VALID_ID_REGEX.test(songId)) {
        return res.status(400).json({ error: "Invalid song identifier" });
      }
      const { db } = getFirebase();
      const lyricsSnap = await db.collection("lyrics").doc(songId).get();
      if (!lyricsSnap.exists || lyricsSnap.data().available !== true) {
        return res.status(404).json({ error: "Lyrics unavailable" });
      }
      return res.json(lyricsSnap.data());
    } catch (err) {
      return res.status(500).json({ error: "Failed to load lyrics" });
    }
  };
  app.get("/api/music/:songId/lyrics", authMiddleware, lyricsMusicHandler);
  app.get("/api/lyrics/:songId", authMiddleware, lyricsMusicHandler);

  // Admin Catalog & Drive Sync Endpoints (strict role-based authorization)
  app.post("/api/admin/sync", authMiddleware, adminMiddleware, async (req, res) => {
    try {
      const forceFull = Boolean(req.body?.forceFull);
      const result = await syncRunner(forceFull);
      return res.json({ status: "completed", ...result });
    } catch (err) {
      return res.status(500).json({ error: err.message || "Drive synchronization failed" });
    }
  });

  app.get("/api/admin/sync-status", authMiddleware, adminMiddleware, async (_req, res) => {
    try {
      const { db } = getFirebase();
      const statusSnap = await db.collection("syncStatus").doc("latest").get();
      return res.json(statusSnap.exists ? statusSnap.data() : { status: "idle", totalTracks: 0 });
    } catch (err) {
      return res.status(500).json({ error: "Failed to read sync status" });
    }
  });

  app.patch("/api/admin/songs/:songId", authMiddleware, adminMiddleware, async (req, res) => {
    try {
      const { songId } = req.params;
      if (!VALID_ID_REGEX.test(songId)) {
        return res.status(400).json({ error: "Invalid song identifier" });
      }
      const allowed = [
        "title",
        "artist",
        "album",
        "genre",
        "language",
        "releaseYear",
        "availabilityStatus",
        "metadataStatus",
        "downloadAllowed",
        "artworkUrl",
      ];
      const updates = {};
      for (const key of allowed) {
        if (req.body && req.body[key] !== undefined) {
          updates[key] = req.body[key];
        }
      }
      if (Object.keys(updates).length === 0) {
        return res.status(400).json({ error: "No valid update fields supplied" });
      }
      updates.updatedAt = admin.firestore.FieldValue.serverTimestamp();
      const { db } = getFirebase();
      await db.collection("songs").doc(songId).update(updates);
      return res.json({ status: "updated", songId });
    } catch (err) {
      return res.status(500).json({ error: "Failed to update song metadata" });
    }
  });

  return app;
}

if (require.main === module) {
  const app = createApp();
  const port = parseInt(process.env.PORT || "8080", 10);
  app.listen(port, "0.0.0.0", () => {
    console.log(`Zing Music Backend listening on port ${port}`);
    const intervalMinutes = parseInt(process.env.SYNC_INTERVAL_MINUTES || "15", 10);
    if (process.env.DRIVE_MUSIC_FOLDER_ID && intervalMinutes > 0) {
      setInterval(() => {
        runIncrementalSync(false).catch((e) => console.error("Scheduled sync error:", e.message));
      }, intervalMinutes * 60 * 1000);
    }
  });
}

module.exports = { createApp, getHealthPayload, VALID_ID_REGEX };
