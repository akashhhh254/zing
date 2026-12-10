const crypto = require("node:crypto");
const { google } = require("googleapis");
const admin = require("firebase-admin");
const path = require("path");
const {
  initFirebaseAdmin,
  parseServiceAccountFromEnv,
  encryptSecret,
  decryptSecret,
  getStoredDriveOAuthConfig,
  saveStoredDriveOAuthConfig,
  clearStoredDriveOAuthConfig,
} = require("./authMiddleware");
const { extractMetadataFromBuffer, extractArtworkFromBuffer } = require("./metadataExtractor");

const AUDIO_MIME_PREFIXES = ["audio/"];
const AUDIO_EXTENSIONS = [".mp3", ".m4a", ".aac", ".flac", ".wav", ".ogg", ".opus"];
const IMAGE_EXTENSIONS = [".jpg", ".jpeg", ".png", ".webp"];
const FOLDER_MIME = "application/vnd.google-apps.folder";
const DRIVE_ID_REGEX = /^[a-zA-Z0-9_-]{10,128}$/;
const DRIVE_READONLY_SCOPE = "https://www.googleapis.com/auth/drive.readonly";

const artworkCache = new Map();
let activeSyncPromise = null;

async function runWithConcurrency(items, concurrency, worker) {
  if (!Array.isArray(items) || items.length === 0) return;
  let index = 0;
  const workerCount = Math.max(1, Math.min(concurrency, items.length));
  const workers = Array.from({ length: workerCount }, async () => {
    while (index < items.length) {
      const current = items[index];
      index += 1;
      await worker(current);
    }
  });
  await Promise.all(workers);
}

function getConfiguredDriveFolderIdRaw(storedConfig = null) {
  return (
    (storedConfig?.folderId || "").trim() ||
    (process.env.DRIVE_MUSIC_FOLDER_ID || "").trim() ||
    (process.env.GOOGLE_DRIVE_FOLDER_ID || "").trim()
  );
}

function extractDriveFolderId(rawValue) {
  const raw = String(rawValue || "").trim();
  if (!raw) return "";
  const urlMatch = raw.match(/\/folders\/([a-zA-Z0-9_-]{10,128})/);
  const candidate = urlMatch ? urlMatch[1] : raw.split("?")[0].trim();
  if (!DRIVE_ID_REGEX.test(candidate)) {
    throw new Error(
      "Google Drive folder ID is invalid. Select a Drive folder in Settings or provide a valid folder ID/URL."
    );
  }
  return candidate;
}

function getOAuthClientCredentials() {
  const clientId = (process.env.GOOGLE_DRIVE_CLIENT_ID || "").trim();
  const clientSecret = (process.env.GOOGLE_DRIVE_CLIENT_SECRET || "").trim();
  return { clientId, clientSecret };
}

function buildOAuth2Client(redirectUri = "") {
  const { clientId, clientSecret } = getOAuthClientCredentials();
  if (!clientId || !clientSecret) {
    throw new Error(
      "Google OAuth client credentials (GOOGLE_DRIVE_CLIENT_ID / GOOGLE_DRIVE_CLIENT_SECRET) are not configured on the backend server."
    );
  }
  return new google.auth.OAuth2(clientId, clientSecret, redirectUri || undefined);
}

function isInvalidGrantError(err) {
  const status = err?.code || err?.response?.status;
  const errCode = String(err?.response?.data?.error || err?.message || "").toLowerCase();
  return status === 401 || errCode.includes("invalid_grant") || errCode.includes("invalid_token");
}

async function getDriveClient(dbOverride = null) {
  let db = dbOverride;
  if (!db) {
    try {
      db = initFirebaseAdmin().db;
    } catch {
      db = null;
    }
  }

  const { clientId, clientSecret } = getOAuthClientCredentials();
  const envRefreshToken = (process.env.GOOGLE_DRIVE_REFRESH_TOKEN || "").trim();
  const storedConfig = db ? await getStoredDriveOAuthConfig(db) : null;
  const serviceAccount = parseServiceAccountFromEnv();

  let authClient = null;
  if (clientId && clientSecret && (storedConfig?.encryptedRefreshToken || envRefreshToken)) {
    let refreshToken = envRefreshToken;
    if (!refreshToken && storedConfig?.encryptedRefreshToken) {
      refreshToken = decryptSecret(storedConfig.encryptedRefreshToken);
    }
    if (refreshToken) {
      const oauth2Client = buildOAuth2Client();
      oauth2Client.setCredentials({ refresh_token: refreshToken });
      oauth2Client.on("tokens", (tokens) => {
        if (tokens?.refresh_token && db) {
          try {
            const encrypted = encryptSecret(tokens.refresh_token);
            saveStoredDriveOAuthConfig(db, {
              encryptedRefreshToken: encrypted,
              needsReconnect: false,
              lastError: "",
            }).catch(() => {});
          } catch {
            // Keep active access token even if persistence write is deferred
          }
        }
      });
      authClient = oauth2Client;
    }
  }

  if (!authClient && serviceAccount) {
    authClient = new google.auth.JWT({
      email: serviceAccount.client_email,
      key: serviceAccount.private_key,
      scopes: [DRIVE_READONLY_SCOPE],
    });
  }

  if (!authClient && (process.env.GOOGLE_APPLICATION_CREDENTIALS || "").trim()) {
    authClient = new google.auth.GoogleAuth({
      scopes: [DRIVE_READONLY_SCOPE],
    });
  }

  if (!authClient) {
    throw new Error(
      "Google Drive is not connected yet. Connect your Google account in Zing Music Settings."
    );
  }

  return google.drive({ version: "v3", auth: authClient });
}

async function startDriveOAuthFlow({ db, uid, email, redirectUri }) {
  const oauth2Client = buildOAuth2Client(redirectUri);
  const state = crypto.randomBytes(32).toString("hex");
  const expiresAt = Date.now() + 10 * 60 * 1000;

  await db.collection("oauthStates").doc(state).set({
    uid,
    email: String(email || ""),
    redirectUri,
    expiresAt,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  const authUrl = oauth2Client.generateAuthUrl({
    access_type: "offline",
    prompt: "consent",
    include_granted_scopes: true,
    scope: [DRIVE_READONLY_SCOPE],
    state,
  });

  return { authUrl, redirectUri, state };
}

async function completeDriveOAuthCallback({ db, code, state, redirectUriFallback }) {
  if (!state || typeof state !== "string" || !/^[a-f0-9]{32,128}$/i.test(state)) {
    throw new Error("Invalid OAuth state parameter.");
  }
  if (!code || typeof code !== "string") {
    throw new Error("Authorization code missing from Google callback.");
  }

  const stateRef = db.collection("oauthStates").doc(state);
  const stateSnap = await stateRef.get();
  if (!stateSnap?.exists) {
    throw new Error("OAuth authorization session expired or already used. Please try connecting again.");
  }
  const stateData = stateSnap.data() || {};
  await stateRef.delete().catch(() => {});

  if (Number(stateData.expiresAt || 0) < Date.now()) {
    throw new Error("OAuth authorization session timed out. Please start again from Zing Music.");
  }

  const redirectUri = stateData.redirectUri || redirectUriFallback;
  const oauth2Client = buildOAuth2Client(redirectUri);
  const { tokens } = await oauth2Client.getToken(code);
  oauth2Client.setCredentials(tokens);

  const existing = await getStoredDriveOAuthConfig(db);
  let refreshToken = tokens.refresh_token || "";
  if (!refreshToken && existing?.encryptedRefreshToken) {
    try {
      refreshToken = decryptSecret(existing.encryptedRefreshToken);
    } catch {
      refreshToken = "";
    }
  }
  if (!refreshToken) {
    throw new Error(
      "Google did not return an offline refresh token. Remove Zing Music access in Google Account permissions and reconnect."
    );
  }

  const drive = google.drive({ version: "v3", auth: oauth2Client });
  let connectedEmail = String(stateData.email || "");
  let connectedName = "";
  try {
    const aboutRes = await drive.about.get({ fields: "user(emailAddress,displayName)" });
    connectedEmail = aboutRes.data?.user?.emailAddress || connectedEmail;
    connectedName = aboutRes.data?.user?.displayName || "";
  } catch {
    // Non-fatal if user profile field is omitted
  }

  let folderId = existing?.folderId || "";
  let folderName = existing?.folderName || "";
  if (!folderId) {
    const envRaw = getConfiguredDriveFolderIdRaw(null);
    if (envRaw) {
      try {
        folderId = extractDriveFolderId(envRaw);
        const fMeta = await drive.files.get({
          fileId: folderId,
          fields: "id, name, mimeType",
          supportsAllDrives: true,
        });
        folderName = fMeta.data?.name || "";
      } catch {
        folderId = "";
      }
    }
  }
  if (!folderId) {
    try {
      const zingFolderRes = await drive.files.list({
        q: `mimeType = '${FOLDER_MIME}' and trashed = false and name = 'Zing Music'`,
        fields: "files(id, name)",
        pageSize: 5,
        supportsAllDrives: true,
        includeItemsFromAllDrives: true,
      });
      const match = (zingFolderRes.data?.files || [])[0];
      if (match?.id) {
        folderId = match.id;
        folderName = match.name || "Zing Music";
      }
    } catch {
      // User can select folder interactively inside the app
    }
  }

  const encryptedRefreshToken = encryptSecret(refreshToken);
  await saveStoredDriveOAuthConfig(db, {
    encryptedRefreshToken,
    connectedEmail,
    connectedName,
    connectedByUid: String(stateData.uid || ""),
    folderId,
    folderName,
    needsReconnect: false,
    lastError: "",
  });

  return { connectedEmail, connectedName, folderId, folderName };
}

async function disconnectDriveOAuth({ db }) {
  const existing = await getStoredDriveOAuthConfig(db);
  if (existing?.encryptedRefreshToken) {
    try {
      const token = decryptSecret(existing.encryptedRefreshToken);
      const { clientId, clientSecret } = getOAuthClientCredentials();
      if (clientId && clientSecret && token) {
        const oauth2Client = buildOAuth2Client();
        await oauth2Client.revokeToken(token).catch(() => {});
      }
    } catch {
      // Best-effort Google revocation
    }
  }
  await clearStoredDriveOAuthConfig(db);
  return { disconnected: true };
}

async function listDriveFolders({ db, query = "" }) {
  const drive = await getDriveClient(db);
  const sanitized = String(query || "")
    .trim()
    .replace(/['\\]/g, "")
    .slice(0, 80);
  const qParts = [`mimeType = '${FOLDER_MIME}'`, "trashed = false"];
  if (sanitized) {
    qParts.push(`name contains '${sanitized}'`);
  }
  const res = await drive.files.list({
    q: qParts.join(" and "),
    fields: "files(id, name, modifiedTime)",
    orderBy: "modifiedTime desc",
    pageSize: 50,
    supportsAllDrives: true,
    includeItemsFromAllDrives: true,
  });
  return (res.data?.files || []).map((f) => ({
    id: f.id,
    name: f.name || "Untitled Folder",
    modifiedTime: f.modifiedTime || "",
  }));
}

async function selectDriveFolder({ db, folderIdOrUrl }) {
  const folderId = extractDriveFolderId(folderIdOrUrl);
  if (!folderId) {
    throw new Error("Provide a valid Google Drive folder ID.");
  }
  const drive = await getDriveClient(db);
  const meta = await drive.files.get({
    fileId: folderId,
    fields: "id, name, mimeType, trashed",
    supportsAllDrives: true,
  });
  if (meta.data?.trashed) {
    throw new Error("The selected Google Drive folder is in Trash.");
  }
  if (meta.data?.mimeType !== FOLDER_MIME) {
    throw new Error("The selected item is not a Google Drive folder.");
  }
  const folderName = meta.data?.name || "Zing Music";
  await saveStoredDriveOAuthConfig(db, {
    folderId,
    folderName,
    lastError: "",
  });
  // Reset incremental page token so the next sync indexes the newly selected folder cleanly
  await db.collection("syncState").doc("drive").set({
    startPageToken: null,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  return { folderId, folderName };
}

function isAudioFile(file) {
  if (!file || !file.name) return false;
  if (file.mimeType === FOLDER_MIME) return false;
  const mime = (file.mimeType || "").toLowerCase();
  if (AUDIO_MIME_PREFIXES.some((p) => mime.startsWith(p))) return true;
  const lower = file.name.toLowerCase();
  return AUDIO_EXTENSIONS.some((ext) => lower.endsWith(ext));
}

function isImageFile(file) {
  if (!file || !file.name) return false;
  if (file.mimeType === FOLDER_MIME) return false;
  const mime = (file.mimeType || "").toLowerCase();
  if (mime.startsWith("image/")) return true;
  const lower = file.name.toLowerCase();
  return IMAGE_EXTENSIONS.some((ext) => lower.endsWith(ext));
}

function sanitizeSongId(driveFileId) {
  return `drv_${driveFileId.replace(/[^a-zA-Z0-9_\-]/g, "_")}`.slice(0, 128);
}

function normalizeDriveError(err, fallback, db = null) {
  const status = err?.code || err?.response?.status;
  if (isInvalidGrantError(err)) {
    if (db) {
      saveStoredDriveOAuthConfig(db, {
        needsReconnect: true,
        lastError: "Google Drive authorization expired or was revoked.",
      }).catch(() => {});
    }
    return new Error(
      "Google Drive authorization expired or was revoked. Tap Reconnect Google Drive in Zing Music Settings."
    );
  }
  if (status === 404) {
    return new Error("Google Drive folder or file was not found. Select a valid music folder in Settings.");
  }
  if (status === 403) {
    return new Error(
      "Google Drive access denied. Verify read-only Drive permission by reconnecting your Google account."
    );
  }
  if (status === 429) {
    return new Error("Google Drive API quota limit reached. Sync will retry automatically.");
  }
  return err instanceof Error ? err : new Error(fallback);
}

function isFatalDriveError(err) {
  const status = err?.code || err?.response?.status;
  return (
    isInvalidGrantError(err) ||
    status === 403 ||
    status === 429 ||
    err?.code === "ENOTFOUND"
  );
}

async function fetchHeaderBytesForMetadata(drive, fileId, totalSize = 0, maxBytes = 524288) {
  const requestOptions = { responseType: "arraybuffer" };
  if (totalSize <= 0 || totalSize > maxBytes) {
    requestOptions.headers = { Range: `bytes=0-${maxBytes - 1}` };
  }
  const response = await drive.files.get(
    { fileId, alt: "media", supportsAllDrives: true },
    requestOptions
  );
  return Buffer.from(response.data);
}

async function getFolderAncestors(drive, rootFolderId, parentIds = []) {
  const names = [];
  let current = parentIds[0];
  let depth = 0;
  while (current && current !== rootFolderId && depth < 5) {
    try {
      const res = await drive.files.get({
        fileId: current,
        fields: "id, name, parents",
        supportsAllDrives: true,
      });
      if (res.data?.name) names.push(res.data.name);
      current = res.data?.parents?.[0];
    } catch {
      break;
    }
    depth += 1;
  }
  return names;
}

async function isInsideMusicRoot(drive, rootFolderId, file) {
  if (!rootFolderId) return true;
  let parents = file.parents || [];
  let depth = 0;
  while (parents.length > 0 && depth < 6) {
    if (parents.includes(rootFolderId)) return true;
    try {
      const parentRes = await drive.files.get({
        fileId: parents[0],
        fields: "id, parents",
        supportsAllDrives: true,
      });
      parents = parentRes.data?.parents || [];
    } catch {
      return false;
    }
    depth += 1;
  }
  return false;
}

async function isDuplicateAudioTrack(db, file, fileNameStem, fileSizeBytes) {
  if (!fileNameStem || fileSizeBytes <= 0) return false;
  try {
    const dupSnap = await db
      .collection("songs")
      .where("fileNameStem", "==", fileNameStem)
      .limit(5)
      .get();
    return dupSnap.docs.some((doc) => {
      const data = doc.data();
      return (
        data.driveFileId !== file.id &&
        data.availabilityStatus === "available" &&
        Number(data.fileSizeBytes || 0) === fileSizeBytes
      );
    });
  } catch {
    return false;
  }
}

async function upsertCatalogSong(drive, db, rootFolderId, file, knownFolderNames = null) {
  const songId = sanitizeSongId(file.id);
  const songRef = db.collection("songs").doc(songId);
  const fileSizeBytes = parseInt(file.size || "0", 10) || 0;
  const fileNameStem = path.basename(file.name, path.extname(file.name)).trim().toLowerCase();
  const driveModifiedTime = String(file.modifiedTime || "");

  const existing = await songRef.get();
  if (existing.exists) {
    const prev = existing.data() || {};
    if (
      prev.availabilityStatus === "available" &&
      driveModifiedTime &&
      prev.driveModifiedTime === driveModifiedTime &&
      Number(prev.fileSizeBytes || 0) === fileSizeBytes
    ) {
      return { status: "unchanged" };
    }
  } else if (await isDuplicateAudioTrack(db, file, fileNameStem, fileSizeBytes)) {
    return { status: "duplicate" };
  }

  const folderNames =
    knownFolderNames || (await getFolderAncestors(drive, rootFolderId, file.parents || []));
  const buffer = await fetchHeaderBytesForMetadata(drive, file.id, fileSizeBytes);
  const meta = await extractMetadataFromBuffer(buffer, file.name, folderNames, {
    mimeType: file.mimeType,
    size: fileSizeBytes,
  });

  const basePayload = {
    driveFileId: file.id,
    driveModifiedTime,
    fileNameStem,
    title: meta.title,
    artist: meta.artist,
    album: meta.album,
    genre: meta.genre,
    language: meta.language,
    durationMs: meta.durationMs,
    fileFormat: meta.fileFormat,
    fileSizeBytes,
    releaseYear: meta.releaseYear,
    artworkUrl: meta.hasEmbeddedArtwork ? `/api/music/${songId}/artwork` : "",
    availabilityStatus: "available",
    metadataStatus: meta.metadataStatus,
    downloadAllowed: true,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  };

  if (!existing.exists) {
    await songRef.set({
      ...basePayload,
      playCount: 0,
      trendingScore: 0,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  } else {
    const prev = existing.data();
    if (prev.metadataStatus === "verified") {
      await songRef.update({
        fileSizeBytes,
        driveModifiedTime,
        fileNameStem: basePayload.fileNameStem,
        artworkUrl: prev.artworkUrl || basePayload.artworkUrl,
        availabilityStatus: "available",
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    } else {
      await songRef.update({
        ...basePayload,
        artworkUrl: basePayload.artworkUrl || prev.artworkUrl || "",
      });
    }
  }
  return { status: "upserted" };
}

async function fetchTrackArtwork(songId, song) {
  if (!song?.driveFileId) return null;
  if (artworkCache.has(songId)) {
    return artworkCache.get(songId);
  }
  const drive = await getDriveClient();
  const buffer = await fetchHeaderBytesForMetadata(
    drive,
    song.driveFileId,
    Number(song.fileSizeBytes || 0),
    786432
  );
  let art = await extractArtworkFromBuffer(buffer, `${song.title || "track"}.${song.fileFormat || "mp3"}`);

  if (!art) {
    const candidates = [song.fileNameStem, song.title, song.album]
      .filter((s) => typeof s === "string" && s.trim().length > 1)
      .map((s) => s.trim().replace(/'/g, "\\'").slice(0, 80));
    for (const term of candidates) {
      try {
        const listRes = await drive.files.list({
          q: `name contains '${term}' and mimeType contains 'image/' and trashed = false`,
          fields: "files(id, name, mimeType)",
          pageSize: 3,
          supportsAllDrives: true,
          includeItemsFromAllDrives: true,
        });
        const imgFile = (listRes.data.files || []).find(isImageFile);
        if (imgFile) {
          const imgRes = await drive.files.get(
            { fileId: imgFile.id, alt: "media", supportsAllDrives: true },
            { responseType: "arraybuffer" }
          );
          art = {
            buffer: Buffer.from(imgRes.data),
            mimeType: imgFile.mimeType || "image/jpeg",
          };
          break;
        }
      } catch {
        // Best-effort companion artwork lookup
      }
    }
  }

  if (art) {
    if (artworkCache.size >= 120) {
      const oldestKey = artworkCache.keys().next().value;
      artworkCache.delete(oldestKey);
    }
    artworkCache.set(songId, art);
  }
  return art;
}

async function syncCompanionLyrics(drive, db, file) {
  if (!file.name.toLowerCase().endsWith(".lrc")) return;
  const baseName = file.name.replace(/\.lrc$/i, "").trim().toLowerCase();

  let targetDoc = null;
  const byStem = await db
    .collection("songs")
    .where("fileNameStem", "==", baseName)
    .limit(1)
    .get();
  if (!byStem.empty) {
    targetDoc = byStem.docs[0];
  } else {
    const songsSnap = await db
      .collection("songs")
      .where("availabilityStatus", "==", "available")
      .get();
    targetDoc =
      songsSnap.docs.find((doc) => {
        const title = (doc.data().title || "").trim().toLowerCase();
        return title && (title === baseName || baseName.includes(title));
      }) || null;
  }

  if (!targetDoc) return;

  const res = await drive.files.get(
    { fileId: file.id, alt: "media", supportsAllDrives: true },
    { responseType: "text" }
  );
  const lrcContent = typeof res.data === "string" ? res.data : String(res.data || "");
  if (!lrcContent.trim()) return;
  const hasWordTiming = /<\d{2}:\d{2}\.\d{2,3}>/.test(lrcContent);
  await db.collection("lyrics").doc(targetDoc.id).set({
    songId: targetDoc.id,
    lrcContent: lrcContent.slice(0, 240000),
    language: targetDoc.data().language || "Other",
    hasWordTiming,
    available: true,
    sourceAttribution: "Zing Studio Catalog",
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await targetDoc.ref.update({
    lyricsId: targetDoc.id,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
}

async function executeIncrementalSync(forceFull = false) {
  const { db } = initFirebaseAdmin();
  const storedConfig = await getStoredDriveOAuthConfig(db);
  const rootFolderId = extractDriveFolderId(getConfiguredDriveFolderIdRaw(storedConfig));
  if (!rootFolderId) {
    throw new Error("No Google Drive music folder selected yet. Choose a folder in Zing Music Settings.");
  }

  const drive = await getDriveClient(db);
  const stateRef = db.collection("syncState").doc("drive");
  const statusRef = db.collection("syncStatus").doc("latest");

  await statusRef.set(
    {
      status: "syncing",
      lastProcessedCount: 0,
      lastStartedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  try {
    const stateSnap = await stateRef.get();
    let pageToken = forceFull ? null : stateSnap.data()?.startPageToken || null;
    let processed = 0;
    let skippedFiles = 0;
    let lastProgressWrite = 0;

    const reportProgress = async () => {
      if (processed - lastProgressWrite >= 25) {
        lastProgressWrite = processed;
        await statusRef.set({ status: "syncing", lastProcessedCount: processed }, { merge: true }).catch(() => {});
      }
    };

    if (!pageToken) {
      const folderMeta = await drive.files.get({
        fileId: rootFolderId,
        fields: "id, name, mimeType",
        supportsAllDrives: true,
      });
      if (folderMeta.data?.name && storedConfig?.folderName !== folderMeta.data.name) {
        await saveStoredDriveOAuthConfig(db, {
          folderId: rootFolderId,
          folderName: folderMeta.data.name,
          needsReconnect: false,
          lastError: "",
        }).catch(() => {});
      }

      const startRes = await drive.changes.getStartPageToken({ supportsAllDrives: true });
      const newStartToken = startRes.data.startPageToken;

      const folderQueue = [{ id: rootFolderId, ancestors: [] }];
      const visitedFolders = new Set();
      const pendingLrcFiles = [];

      while (folderQueue.length > 0) {
        const currentFolder = folderQueue.shift();
        if (visitedFolders.has(currentFolder.id)) continue;
        visitedFolders.add(currentFolder.id);

        let nextPageToken = null;
        do {
          const listRes = await drive.files.list({
            q: `'${currentFolder.id}' in parents and trashed = false`,
            fields: "nextPageToken, files(id, name, mimeType, size, parents, trashed, modifiedTime)",
            pageSize: 200,
            pageToken: nextPageToken,
            supportsAllDrives: true,
            includeItemsFromAllDrives: true,
          });
          const audioBatch = [];
          for (const file of listRes.data.files || []) {
            if (file.mimeType === FOLDER_MIME) {
              folderQueue.push({
                id: file.id,
                ancestors: [...currentFolder.ancestors, file.name],
              });
            } else if (isAudioFile(file)) {
              audioBatch.push(file);
            } else if (file.name && file.name.toLowerCase().endsWith(".lrc")) {
              pendingLrcFiles.push(file);
            }
          }

          await runWithConcurrency(audioBatch, 5, async (file) => {
            try {
              const outcome = await upsertCatalogSong(
                drive,
                db,
                rootFolderId,
                file,
                currentFolder.ancestors
              );
              if (outcome.status === "duplicate") {
                skippedFiles += 1;
              } else if (outcome.status === "upserted") {
                processed += 1;
                await reportProgress();
              }
            } catch (fileErr) {
              if (isFatalDriveError(fileErr)) throw fileErr;
              skippedFiles += 1;
              console.warn(`Skipping Drive audio file "${file.name}":`, fileErr?.message || fileErr);
            }
          });

          nextPageToken = listRes.data.nextPageToken;
        } while (nextPageToken);
      }

      await runWithConcurrency(pendingLrcFiles, 5, async (lrcFile) => {
        try {
          await syncCompanionLyrics(drive, db, lrcFile);
        } catch (lrcErr) {
          if (isFatalDriveError(lrcErr)) throw lrcErr;
          skippedFiles += 1;
          console.warn(`Skipping LRC file "${lrcFile.name}":`, lrcErr?.message || lrcErr);
        }
      });

      await stateRef.set({
        startPageToken: newStartToken,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    } else {
      let currentToken = pageToken;
      let latestNewStartToken = pageToken;
      while (currentToken) {
        const changesRes = await drive.changes.list({
          pageToken: currentToken,
          fields: "nextPageToken, newStartPageToken, changes(fileId, removed, file(id, name, mimeType, size, parents, trashed, modifiedTime))",
          pageSize: 200,
          supportsAllDrives: true,
          includeItemsFromAllDrives: true,
        });
        for (const change of changesRes.data.changes || []) {
          const songId = sanitizeSongId(change.fileId);
          if (change.removed || change.file?.trashed) {
            const ref = db.collection("songs").doc(songId);
            const snap = await ref.get();
            if (snap.exists) {
              await ref.update({
                availabilityStatus: "unavailable",
                updatedAt: admin.firestore.FieldValue.serverTimestamp(),
              });
              processed += 1;
              await reportProgress();
            }
          } else if (change.file && (await isInsideMusicRoot(drive, rootFolderId, change.file))) {
            try {
              if (isAudioFile(change.file)) {
                const outcome = await upsertCatalogSong(drive, db, rootFolderId, change.file);
                if (outcome.status === "duplicate") {
                  skippedFiles += 1;
                } else if (outcome.status === "upserted") {
                  processed += 1;
                  await reportProgress();
                }
              } else if (change.file.name && change.file.name.toLowerCase().endsWith(".lrc")) {
                await syncCompanionLyrics(drive, db, change.file);
              }
            } catch (changeErr) {
              if (isFatalDriveError(changeErr)) throw changeErr;
              skippedFiles += 1;
              console.warn(
                `Skipping changed Drive file "${change.file.name || change.fileId}":`,
                changeErr?.message || changeErr
              );
            }
          }
        }
        if (changesRes.data.newStartPageToken) {
          latestNewStartToken = changesRes.data.newStartPageToken;
        }
        currentToken = changesRes.data.nextPageToken || null;
      }
      await stateRef.set({
        startPageToken: latestNewStartToken,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }

    const totalSnap = await db
      .collection("songs")
      .where("availabilityStatus", "==", "available")
      .count()
      .get();

    await statusRef.set({
      status: "idle",
      totalTracks: totalSnap.data().count,
      lastProcessedCount: processed,
      skippedFiles,
      lastSyncedAt: admin.firestore.FieldValue.serverTimestamp(),
      lastError: "",
    });
    return { processed, skippedFiles, totalTracks: totalSnap.data().count };
  } catch (err) {
    const cleanErr = normalizeDriveError(err, "Synchronization error", db);
    await statusRef.set(
      {
        status: "error",
        lastError: cleanErr.message,
        lastSyncedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    throw cleanErr;
  }
}

async function runIncrementalSync(forceFull = false) {
  if (activeSyncPromise) {
    return activeSyncPromise;
  }
  activeSyncPromise = executeIncrementalSync(forceFull).finally(() => {
    activeSyncPromise = null;
  });
  return activeSyncPromise;
}

module.exports = {
  extractDriveFolderId,
  getConfiguredDriveFolderIdRaw,
  getDriveClient,
  startDriveOAuthFlow,
  completeDriveOAuthCallback,
  disconnectDriveOAuth,
  listDriveFolders,
  selectDriveFolder,
  isAudioFile,
  isImageFile,
  sanitizeSongId,
  normalizeDriveError,
  isInvalidGrantError,
  fetchTrackArtwork,
  runIncrementalSync,
};
