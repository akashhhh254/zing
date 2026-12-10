const { google } = require("googleapis");
const admin = require("firebase-admin");
const path = require("path");
const { initFirebaseAdmin, parseServiceAccountFromEnv } = require("./authMiddleware");
const { extractMetadataFromBuffer } = require("./metadataExtractor");

const AUDIO_MIME_PREFIXES = ["audio/"];
const AUDIO_EXTENSIONS = [".mp3", ".m4a", ".aac", ".flac", ".wav", ".ogg", ".opus"];
const FOLDER_MIME = "application/vnd.google-apps.folder";
const DRIVE_ID_REGEX = /^[a-zA-Z0-9_-]{10,128}$/;

function extractDriveFolderId(rawValue) {
  const raw = String(rawValue || "").trim();
  if (!raw) return "";
  const urlMatch = raw.match(/\/folders\/([a-zA-Z0-9_-]{10,128})/);
  const candidate = urlMatch ? urlMatch[1] : raw.split("?")[0].trim();
  if (!DRIVE_ID_REGEX.test(candidate)) {
    throw new Error(
      "DRIVE_MUSIC_FOLDER_ID is invalid. Provide a valid Google Drive folder ID or folder URL."
    );
  }
  return candidate;
}

function getDriveClient() {
  const serviceAccount = parseServiceAccountFromEnv();
  let authClient;
  if (serviceAccount) {
    authClient = new google.auth.JWT({
      email: serviceAccount.client_email,
      key: serviceAccount.private_key,
      scopes: ["https://www.googleapis.com/auth/drive.readonly"],
    });
  } else {
    authClient = new google.auth.GoogleAuth({
      scopes: ["https://www.googleapis.com/auth/drive.readonly"],
    });
  }
  return google.drive({ version: "v3", auth: authClient });
}

function isAudioFile(file) {
  if (!file || !file.name) return false;
  if (file.mimeType === FOLDER_MIME) return false;
  const mime = (file.mimeType || "").toLowerCase();
  if (AUDIO_MIME_PREFIXES.some((p) => mime.startsWith(p))) return true;
  const lower = file.name.toLowerCase();
  return AUDIO_EXTENSIONS.some((ext) => lower.endsWith(ext));
}

function sanitizeSongId(driveFileId) {
  return `drv_${driveFileId.replace(/[^a-zA-Z0-9_\-]/g, "_")}`.slice(0, 128);
}

function normalizeDriveError(err, fallback) {
  const status = err?.code || err?.response?.status;
  if (status === 404) {
    return new Error("Google Drive folder or file was not found. Verify DRIVE_MUSIC_FOLDER_ID.");
  }
  if (status === 403) {
    return new Error(
      "Google Drive access denied. Ensure the Zing Music folder is shared with your Service Account email."
    );
  }
  if (status === 429) {
    return new Error("Google Drive API quota limit reached. Sync will retry automatically.");
  }
  return err instanceof Error ? err : new Error(fallback);
}

function isFatalDriveError(err) {
  const status = err?.code || err?.response?.status;
  return status === 401 || status === 403 || status === 429 || err?.code === "ENOTFOUND";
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

async function upsertCatalogSong(drive, db, rootFolderId, file, knownFolderNames = null) {
  const songId = sanitizeSongId(file.id);
  const songRef = db.collection("songs").doc(songId);
  const fileSizeBytes = parseInt(file.size || "0", 10) || 0;
  const folderNames =
    knownFolderNames || (await getFolderAncestors(drive, rootFolderId, file.parents || []));
  const buffer = await fetchHeaderBytesForMetadata(drive, file.id, fileSizeBytes);
  const meta = await extractMetadataFromBuffer(buffer, file.name, folderNames, {
    mimeType: file.mimeType,
    size: fileSizeBytes,
  });

  const existing = await songRef.get();
  const basePayload = {
    driveFileId: file.id,
    fileNameStem: path.basename(file.name, path.extname(file.name)).trim().toLowerCase(),
    title: meta.title,
    artist: meta.artist,
    album: meta.album,
    genre: meta.genre,
    language: meta.language,
    durationMs: meta.durationMs,
    fileFormat: meta.fileFormat,
    fileSizeBytes,
    releaseYear: meta.releaseYear,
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
        fileNameStem: basePayload.fileNameStem,
        availabilityStatus: "available",
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    } else {
      await songRef.update(basePayload);
    }
  }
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

async function runIncrementalSync(forceFull = false) {
  const { db } = initFirebaseAdmin();
  const rootFolderId = extractDriveFolderId(process.env.DRIVE_MUSIC_FOLDER_ID);
  if (!rootFolderId) {
    throw new Error("DRIVE_MUSIC_FOLDER_ID environment variable is not configured.");
  }

  const drive = getDriveClient();
  const stateRef = db.collection("syncState").doc("drive");
  const statusRef = db.collection("syncStatus").doc("latest");

  await statusRef.set(
    {
      status: "syncing",
      lastStartedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  try {
    const stateSnap = await stateRef.get();
    let pageToken = forceFull ? null : stateSnap.data()?.startPageToken || null;
    let processed = 0;
    let skippedFiles = 0;

    if (!pageToken) {
      // Verify root folder accessibility before scanning
      await drive.files.get({
        fileId: rootFolderId,
        fields: "id, name, mimeType",
        supportsAllDrives: true,
      });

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
            pageSize: 100,
            pageToken: nextPageToken,
            supportsAllDrives: true,
            includeItemsFromAllDrives: true,
          });
          for (const file of listRes.data.files || []) {
            if (file.mimeType === FOLDER_MIME) {
              folderQueue.push({
                id: file.id,
                ancestors: [...currentFolder.ancestors, file.name],
              });
            } else if (isAudioFile(file)) {
              try {
                await upsertCatalogSong(drive, db, rootFolderId, file, currentFolder.ancestors);
                processed += 1;
              } catch (fileErr) {
                if (isFatalDriveError(fileErr)) throw fileErr;
                skippedFiles += 1;
                console.warn(`Skipping Drive audio file "${file.name}":`, fileErr?.message || fileErr);
              }
            } else if (file.name && file.name.toLowerCase().endsWith(".lrc")) {
              pendingLrcFiles.push(file);
            }
          }
          nextPageToken = listRes.data.nextPageToken;
        } while (nextPageToken);
      }

      // Sync LRC files after audio tracks are indexed
      for (const lrcFile of pendingLrcFiles) {
        try {
          await syncCompanionLyrics(drive, db, lrcFile);
        } catch (lrcErr) {
          if (isFatalDriveError(lrcErr)) throw lrcErr;
          skippedFiles += 1;
          console.warn(`Skipping LRC file "${lrcFile.name}":`, lrcErr?.message || lrcErr);
        }
      }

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
          fields: "nextPageToken, newStartPageToken, changes(fileId, removed, file(id, name, mimeType, size, parents, trashed))",
          pageSize: 100,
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
            }
          } else if (change.file && (await isInsideMusicRoot(drive, rootFolderId, change.file))) {
            try {
              if (isAudioFile(change.file)) {
                await upsertCatalogSong(drive, db, rootFolderId, change.file);
                processed += 1;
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
    const cleanErr = normalizeDriveError(err, "Synchronization error");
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

module.exports = {
  extractDriveFolderId,
  getDriveClient,
  isAudioFile,
  sanitizeSongId,
  normalizeDriveError,
  runIncrementalSync,
};
