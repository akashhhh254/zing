require("dotenv").config();
const express = require("express");
const helmet = require("helmet");
const cors = require("cors");
const rateLimit = require("express-rate-limit");
const admin = require("firebase-admin");
const {
  initFirebaseAdmin,
  getDriveAuthStatus,
  getStoredDriveOAuthConfig,
  isOwnerOrAdminUser,
  requireFirebaseAuth,
  requireAdminRole,
} = require("./authMiddleware");
const {
  runIncrementalSync,
  extractDriveFolderId,
  getConfiguredDriveFolderIdRaw,
  fetchTrackArtwork,
  startDriveOAuthFlow,
  completeDriveOAuthCallback,
  disconnectDriveOAuth,
  listDriveFolders,
  selectDriveFolder,
} = require("./driveSync");
const { getAudioDeliveryProvider } = require("./audioDelivery");

const VALID_ID_REGEX = /^[a-zA-Z0-9_\-]{1,128}$/;

function escapeHtml(raw) {
  return String(raw || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function toTimestampMillis(value) {
  if (!value) return 0;
  if (typeof value.toMillis === "function") return value.toMillis();
  if (typeof value._seconds === "number") return value._seconds * 1000;
  if (typeof value.seconds === "number") return value.seconds * 1000;
  if (typeof value === "number") return value;
  const parsed = Date.parse(String(value));
  return Number.isNaN(parsed) ? 0 : parsed;
}

function resolveRequestRedirectUri(req) {
  const configured = (process.env.DRIVE_OAUTH_REDIRECT_URI || "").trim();
  if (configured) return configured;
  const forwardedProto = String(req.headers["x-forwarded-proto"] || "").split(",")[0].trim();
  const proto = forwardedProto || req.protocol || "https";
  const host = req.get("host");
  return `${proto}://${host}/api/drive/oauth/callback`;
}

function renderOAuthCallbackHtml({ success, title, detail, email = "", folderName = "" }) {
  const safeTitle = escapeHtml(title);
  const safeDetail = escapeHtml(detail);
  const safeEmail = escapeHtml(email);
  const safeFolder = escapeHtml(folderName);
  const accent = success ? "#D4AF37" : "#F26B6B";
  const badge = success ? "CONNECTED" : "ACTION NEEDED";
  const metaLine = success
    ? [safeEmail ? `Account: ${safeEmail}` : "", safeFolder ? `Folder: ${safeFolder}` : ""]
        .filter(Boolean)
        .join(" &bull; ")
    : "";

  return `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>Zing Music &mdash; ${safeTitle}</title>
  <style>
    body {
      margin: 0;
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      background: #0B0D12;
      color: #F4F5F7;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      padding: 24px;
      box-sizing: border-box;
    }
    .card {
      max-width: 420px;
      width: 100%;
      background: #141821;
      border: 1px solid rgba(212, 175, 55, 0.3);
      border-radius: 20px;
      padding: 28px;
      text-align: center;
    }
    .badge {
      display: inline-block;
      padding: 4px 12px;
      border-radius: 999px;
      font-size: 11px;
      font-weight: 700;
      letter-spacing: 0.08em;
      color: #0B0D12;
      background: ${accent};
      margin-bottom: 14px;
    }
    h1 { font-size: 20px; margin: 0 0 10px; }
    p { font-size: 14px; line-height: 1.5; color: #B4BAC6; margin: 0 0 18px; }
    .meta { font-size: 13px; color: #E5C158; margin-bottom: 20px; }
    .btn {
      display: inline-block;
      background: #D4AF37;
      color: #0B0D12;
      text-decoration: none;
      font-weight: 700;
      padding: 12px 22px;
      border-radius: 12px;
      font-size: 14px;
    }
  </style>
</head>
<body>
  <div class="card">
    <div class="badge">${badge}</div>
    <h1>${safeTitle}</h1>
    <p>${safeDetail}</p>
    ${metaLine ? `<div class="meta">${metaLine}</div>` : ""}
    <a class="btn" href="zingmusic://drive-connected">Return to Zing Music</a>
  </div>
</body>
</html>`;
}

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
    methods: ["GET", "POST", "PUT", "PATCH", "DELETE"],
    allowedHeaders: ["Authorization", "Content-Type", "Range"],
    exposedHeaders: ["Content-Range", "Accept-Ranges", "Content-Length", "Content-Type"],
  });
}

function getHealthPayload(storedConfig = null, syncData = null) {
  let driveFolderId = "";
  let driveFolderConfigured = false;
  try {
    driveFolderId = extractDriveFolderId(getConfiguredDriveFolderIdRaw(storedConfig));
    driveFolderConfigured = Boolean(driveFolderId);
  } catch {
    driveFolderConfigured = false;
  }
  const driveAuth = getDriveAuthStatus(storedConfig);
  const syncedMillis = toTimestampMillis(syncData?.lastSyncedAt);
  return {
    status: "ok",
    service: "zing-music-backend",
    timestamp: new Date().toISOString(),
    deliveryMode:
      process.env.AUDIO_DELIVERY_MODE === "cdn" && (process.env.CDN_BASE_URL || "").trim()
        ? "cdn"
        : "drive",
    driveFolderConfigured,
    driveFolderId,
    driveFolderName: storedConfig?.folderName || "",
    driveCredentialsConfigured: driveAuth.driveCredentialsConfigured,
    oauthClientConfigured: driveAuth.oauthClientConfigured,
    driveAuthMode: driveAuth.driveAuthMode,
    driveConnectedEmail: driveAuth.connectedEmail,
    needsReconnect: driveAuth.needsReconnect,
    totalTracks: Number(syncData?.totalTracks || 0),
    lastSyncedAt: syncedMillis > 0 ? new Date(syncedMillis).toISOString() : null,
  };
}

function createApp(deps = {}) {
  const getFirebase = deps.initFirebaseAdmin || initFirebaseAdmin;
  const syncRunner = deps.runIncrementalSync || runIncrementalSync;
  const deliveryProviderFactory = deps.getAudioDeliveryProvider || getAudioDeliveryProvider;
  const authMiddleware = deps.requireFirebaseAuth || requireFirebaseAuth;
  const adminMiddleware = deps.requireAdminRole || requireAdminRole;
  const artworkFetcher = deps.fetchTrackArtwork || fetchTrackArtwork;
  const driveOps = {
    startOAuth: deps.startDriveOAuthFlow || startDriveOAuthFlow,
    completeOAuth: deps.completeDriveOAuthCallback || completeDriveOAuthCallback,
    disconnectOAuth: deps.disconnectDriveOAuth || disconnectDriveOAuth,
    listFolders: deps.listDriveFolders || listDriveFolders,
    selectFolder: deps.selectDriveFolder || selectDriveFolder,
  };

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

  const loadLiveStatus = async () => {
    try {
      const { db } = getFirebase();
      const [storedConfig, statusSnap] = await Promise.all([
        getStoredDriveOAuthConfig(db),
        db.collection("syncStatus").doc("latest").get().catch(() => null),
      ]);
      const syncData = statusSnap?.exists ? statusSnap.data() : null;
      return { base: getHealthPayload(storedConfig, syncData), syncData };
    } catch {
      return { base: getHealthPayload(), syncData: null };
    }
  };

  // Public liveness & readiness health endpoints (no secret values exposed)
  app.get("/health", async (_req, res) => {
    const { base } = await loadLiveStatus();
    res.json(base);
  });
  app.get("/api/health", async (_req, res) => {
    const { base } = await loadLiveStatus();
    res.json(base);
  });

  // Session & identity verification endpoints (auto-bootstraps initial owner if /admins is empty)
  const verifySessionHandler = async (req, res) => {
    try {
      let isAdmin = false;
      try {
        const { db } = getFirebase();
        const check = await isOwnerOrAdminUser(db, req.user);
        isAdmin = Boolean(check.allowed);
      } catch {
        isAdmin = false;
      }
      return res.json({
        authenticated: true,
        uid: req.user.uid,
        email: req.user.email || "",
        displayName: req.user.name || req.user.displayName || "",
        isAdmin,
      });
    } catch {
      return res.status(500).json({ error: "Failed to verify session" });
    }
  };
  app.post("/api/auth/verify", authMiddleware, verifySessionHandler);
  app.get("/api/auth/me", authMiddleware, verifySessionHandler);

  // Authenticated Google Drive Cloud connection status
  const cloudStatusHandler = async (_req, res) => {
    const { base, syncData } = await loadLiveStatus();
    return res.json({
      status: syncData?.status || "idle",
      deliveryMode: base.deliveryMode,
      driveAuthMode: base.driveAuthMode,
      oauthClientConfigured: base.oauthClientConfigured,
      driveFolderConfigured: base.driveFolderConfigured,
      driveFolderId: base.driveFolderId,
      driveFolderName: base.driveFolderName,
      driveCredentialsConfigured: base.driveCredentialsConfigured,
      driveConnectedEmail: base.driveConnectedEmail,
      needsReconnect: base.needsReconnect,
      totalTracks: base.totalTracks,
      lastSyncedAt: base.lastSyncedAt,
      lastError: syncData?.lastError || "",
    });
  };
  app.get("/api/cloud/status", authMiddleware, cloudStatusHandler);
  app.get("/api/drive/status", authMiddleware, cloudStatusHandler);

  // One-time interactive Google Drive OAuth 2.0 connection endpoints
  app.post("/api/drive/connect/start", authMiddleware, adminMiddleware, async (req, res) => {
    try {
      const { db } = getFirebase();
      const redirectUri = resolveRequestRedirectUri(req);
      const result = await driveOps.startOAuth({
        db,
        uid: req.user.uid,
        email: req.user.email || "",
        redirectUri,
      });
      return res.json(result);
    } catch (err) {
      return res.status(400).json({
        error: err?.message || "Unable to initiate Google Drive connection",
      });
    }
  });

  app.get("/api/drive/oauth/callback", async (req, res) => {
    try {
      if (req.query.error) {
        const errMsg =
          req.query.error === "access_denied"
            ? "Google Drive permission request was cancelled. Return to Zing Music to try again."
            : `Google returned an error: ${String(req.query.error)}`;
        return res.status(400).type("html").send(
          renderOAuthCallbackHtml({
            success: false,
            title: "Drive Connection Cancelled",
            detail: errMsg,
          })
        );
      }
      const { db } = getFirebase();
      const redirectUriFallback = resolveRequestRedirectUri(req);
      const result = await driveOps.completeOAuth({
        db,
        code: String(req.query.code || ""),
        state: String(req.query.state || ""),
        redirectUriFallback,
      });
      return res.status(200).type("html").send(
        renderOAuthCallbackHtml({
          success: true,
          title: "Google Drive Connected",
          detail: result.folderId
            ? "Your Google Drive music library is linked. Return to Zing Music to sync and stream your songs."
            : "Your Google account is authorized. Return to Zing Music to choose your music folder.",
          email: result.connectedEmail,
          folderName: result.folderName,
        })
      );
    } catch (err) {
      return res.status(400).type("html").send(
        renderOAuthCallbackHtml({
          success: false,
          title: "Connection Failed",
          detail: err?.message || "Could not complete Google Drive authorization.",
        })
      );
    }
  });

  app.post("/api/drive/disconnect", authMiddleware, adminMiddleware, async (_req, res) => {
    try {
      const { db } = getFirebase();
      const result = await driveOps.disconnectOAuth({ db });
      return res.json(result);
    } catch (err) {
      return res.status(500).json({ error: err?.message || "Failed to disconnect Google Drive" });
    }
  });

  app.get("/api/drive/folders", authMiddleware, adminMiddleware, async (req, res) => {
    try {
      const { db } = getFirebase();
      const query = req.query.q ? String(req.query.q) : "";
      const folders = await driveOps.listFolders({ db, query });
      return res.json({ folders });
    } catch (err) {
      return res.status(400).json({ error: err?.message || "Unable to list Google Drive folders" });
    }
  });

  app.post("/api/drive/folder", authMiddleware, adminMiddleware, async (req, res) => {
    try {
      const { db } = getFirebase();
      const folderIdOrUrl = String(req.body?.folderId || "");
      const result = await driveOps.selectFolder({ db, folderIdOrUrl });
      return res.json(result);
    } catch (err) {
      return res.status(400).json({ error: err?.message || "Unable to save Google Drive folder" });
    }
  });

  // Paginated music catalog listing (primary /api/music and /api/catalog alias)
  const listMusicHandler = async (req, res) => {
    try {
      const { db } = getFirebase();
      const parsedLimit = parseInt(String(req.query.limit || "50"), 10);
      const limit = Number.isNaN(parsedLimit) ? 50 : Math.min(Math.max(parsedLimit, 1), 500);
      const language = req.query.language ? String(req.query.language).trim().slice(0, 60) : null;
      const genre = req.query.genre ? String(req.query.genre).trim().slice(0, 80) : null;
      const q = req.query.q ? String(req.query.q).trim().toLowerCase().slice(0, 100) : null;
      const cursor = req.query.cursor ? String(req.query.cursor).trim() : null;

      if (cursor && !VALID_ID_REGEX.test(cursor)) {
        return res.status(400).json({ error: "Invalid pagination cursor" });
      }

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
  app.get("/api/cloud/tracks", authMiddleware, listMusicHandler);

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

  // Authorized full-track streaming with HTTP Range support (full track length)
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
        if (code === 401) return res.status(503).json({ error: "Google Drive authorization expired. Reconnect in Settings." });
        if (code === 404) return res.status(404).json({ error: "Audio file not found in Drive" });
        if (code === 429) return res.status(429).json({ error: "Google Drive rate limit reached. Try again shortly." });
        if (code === 403) return res.status(503).json({ error: "Drive storage access error. Reconnect your Google account." });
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

  // Embedded or companion Drive artwork streaming
  const artworkHandler = async (req, res) => {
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
      const art = await artworkFetcher(songId, song);
      if (!art || !art.buffer || art.buffer.length === 0) {
        return res.status(404).json({ error: "Artwork not found" });
      }
      res.set("Content-Type", art.mimeType || "image/jpeg");
      res.set("Cache-Control", "private, max-age=3600");
      return res.status(200).send(art.buffer);
    } catch {
      return res.status(404).json({ error: "Artwork unavailable" });
    }
  };
  app.get("/api/music/:songId/artwork", authMiddleware, artworkHandler);
  app.get("/api/artwork/:songId", authMiddleware, artworkHandler);

  // Admin Catalog & Drive Sync Endpoints
  const triggerSyncHandler = async (req, res) => {
    try {
      const forceFull = Boolean(req.body?.forceFull);
      if (req.body?.async === true || req.query?.async === "true") {
        syncRunner(forceFull).catch((err) => {
          console.error("Background Drive sync error:", err?.message || err);
        });
        return res.status(202).json({ status: "started", processed: 0, skippedFiles: 0, totalTracks: 0 });
      }
      const result = await syncRunner(forceFull);
      return res.json({ status: "completed", ...result });
    } catch (err) {
      return res.status(500).json({ error: err.message || "Drive synchronization failed" });
    }
  };
  app.post("/api/admin/sync", authMiddleware, adminMiddleware, triggerSyncHandler);
  app.post("/api/cloud/sync", authMiddleware, adminMiddleware, triggerSyncHandler);

  const syncStatusHandler = async (_req, res) => {
    try {
      const { db } = getFirebase();
      const statusSnap = await db.collection("syncStatus").doc("latest").get();
      return res.json(statusSnap.exists ? statusSnap.data() : { status: "idle", totalTracks: 0 });
    } catch (err) {
      return res.status(500).json({ error: "Failed to read sync status" });
    }
  };
  app.get("/api/admin/sync-status", authMiddleware, adminMiddleware, syncStatusHandler);
  app.get("/api/cloud/sync/status", authMiddleware, adminMiddleware, syncStatusHandler);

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
    if (intervalMinutes > 0) {
      setInterval(async () => {
        try {
          const { db } = initFirebaseAdmin();
          const storedConfig = await getStoredDriveOAuthConfig(db);
          if (getConfiguredDriveFolderIdRaw(storedConfig)) {
            await runIncrementalSync(false);
          }
        } catch (e) {
          console.error("Scheduled sync error:", e.message);
        }
      }, intervalMinutes * 60 * 1000);
    }
  });
}

module.exports = { createApp, getHealthPayload, renderOAuthCallbackHtml, VALID_ID_REGEX };
