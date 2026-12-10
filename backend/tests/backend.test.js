const test = require("node:test");
const assert = require("node:assert/strict");
const http = require("node:http");
const { Readable } = require("node:stream");

const {
  encryptSecret,
  decryptSecret,
  getDriveAuthStatus,
} = require("../src/authMiddleware");
const {
  extractDriveFolderId,
  sanitizeSongId,
  normalizeDriveError,
  isInvalidGrantError,
} = require("../src/driveSync");
const { detectLanguage, parseFilenameFallback } = require("../src/metadataExtractor");
const { parseHttpRange } = require("../src/audioDelivery");
const { createApp, renderOAuthCallbackHtml } = require("../src/server");

test("extractDriveFolderId handles bare ID, full Drive URL, and rejects invalid IDs", () => {
  assert.equal(
    extractDriveFolderId("1ZyrNHGH_gaKmqWkjwIDkr6p4OTDLieUD"),
    "1ZyrNHGH_gaKmqWkjwIDkr6p4OTDLieUD"
  );
  assert.equal(
    extractDriveFolderId("https://drive.google.com/drive/u/2/folders/1ZyrNHGH_gaKmqWkjwIDkr6p4OTDLieUD?usp=sharing"),
    "1ZyrNHGH_gaKmqWkjwIDkr6p4OTDLieUD"
  );
  assert.equal(extractDriveFolderId(""), "");
  assert.throws(() => extractDriveFolderId("bad"), /invalid/i);
});

test("encryptSecret and decryptSecret roundtrip AES-256-GCM safely", () => {
  const prevKey = process.env.DRIVE_TOKEN_ENCRYPTION_KEY;
  process.env.DRIVE_TOKEN_ENCRYPTION_KEY = "unit-test-encryption-seed-value";
  try {
    const token = "1//0gUnitTestRefreshTokenSecret";
    const cipher = encryptSecret(token);
    assert.ok(cipher.startsWith("v1:"));
    assert.notEqual(cipher.includes(token), true);
    assert.equal(decryptSecret(cipher), token);
  } finally {
    process.env.DRIVE_TOKEN_ENCRYPTION_KEY = prevKey;
  }
});

test("getDriveAuthStatus distinguishes oauth2, oauth2_pending, and oauth2_needs_reconnect", () => {
  const prevId = process.env.GOOGLE_DRIVE_CLIENT_ID;
  const prevSecret = process.env.GOOGLE_DRIVE_CLIENT_SECRET;
  const prevRefresh = process.env.GOOGLE_DRIVE_REFRESH_TOKEN;
  process.env.GOOGLE_DRIVE_CLIENT_ID = "client-id";
  process.env.GOOGLE_DRIVE_CLIENT_SECRET = "client-secret";
  process.env.GOOGLE_DRIVE_REFRESH_TOKEN = "";
  try {
    const pending = getDriveAuthStatus(null);
    assert.equal(pending.oauthClientConfigured, true);
    assert.equal(pending.driveAuthMode, "oauth2_pending");
    assert.equal(pending.driveCredentialsConfigured, false);

    const connected = getDriveAuthStatus({
      encryptedRefreshToken: "v1:a:b:c",
      connectedEmail: "music@example.com",
      needsReconnect: false,
    });
    assert.equal(connected.driveAuthMode, "oauth2");
    assert.equal(connected.driveCredentialsConfigured, true);
    assert.equal(connected.connectedEmail, "music@example.com");

    const revoked = getDriveAuthStatus({
      encryptedRefreshToken: "v1:a:b:c",
      connectedEmail: "music@example.com",
      needsReconnect: true,
    });
    assert.equal(revoked.driveAuthMode, "oauth2_needs_reconnect");
    assert.equal(revoked.needsReconnect, true);
  } finally {
    process.env.GOOGLE_DRIVE_CLIENT_ID = prevId;
    process.env.GOOGLE_DRIVE_CLIENT_SECRET = prevSecret;
    process.env.GOOGLE_DRIVE_REFRESH_TOKEN = prevRefresh;
  }
});

test("renderOAuthCallbackHtml escapes untrusted values against XSS", () => {
  const html = renderOAuthCallbackHtml({
    success: false,
    title: "<script>alert(1)</script>",
    detail: 'Bad "input"',
  });
  assert.equal(html.includes("<script>alert(1)</script>"), false);
  assert.ok(html.includes("&lt;script&gt;alert(1)&lt;/script&gt;"));
});

test("sanitizeSongId strips unsafe characters", () => {
  assert.equal(sanitizeSongId("abc/123?x"), "drv_abc_123_x");
});

test("detectLanguage and parseFilenameFallback handle Indian & English music hints", () => {
  assert.equal(detectLanguage(["Hindi", "Bollywood Hits"]), "Hindi");
  assert.equal(detectLanguage(["Punjabi", "Bhangra"]), "Punjabi");
  assert.equal(detectLanguage(["Tamil"]), "Tamil");
  assert.equal(detectLanguage(["English"]), "English");

  const parsed = parseFilenameFallback("Arijit Singh - Kesariya.mp3");
  assert.equal(parsed.artist, "Arijit Singh");
  assert.equal(parsed.title, "Kesariya");
  assert.equal(parsed.format, "mp3");
});

test("parseHttpRange parses partial, open-ended, suffix, and invalid ranges", () => {
  assert.deepEqual(parseHttpRange("bytes=0-1023", 5000), {
    invalid: false,
    start: 0,
    end: 1023,
    chunkSize: 1024,
  });
  assert.deepEqual(parseHttpRange("bytes=4000-", 5000), {
    invalid: false,
    start: 4000,
    end: 4999,
    chunkSize: 1000,
  });
  assert.deepEqual(parseHttpRange("bytes=-500", 5000), {
    invalid: false,
    start: 4500,
    end: 4999,
    chunkSize: 500,
  });
  assert.equal(parseHttpRange("bytes=6000-7000", 5000).invalid, true);
  assert.equal(parseHttpRange("invalid-header", 5000).invalid, true);
});

async function startTestServer(app) {
  return new Promise((resolve) => {
    const server = http.createServer(app);
    server.listen(0, "127.0.0.1", () => {
      const addr = server.address();
      resolve({ server, baseUrl: `http://127.0.0.1:${addr.port}` });
    });
  });
}

test("GET /health reports readiness without leaking secrets", async () => {
  const app = createApp();
  const { server, baseUrl } = await startTestServer(app);
  try {
    const res = await fetch(`${baseUrl}/health`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.status, "ok");
    assert.equal(body.service, "zing-music-backend");
    assert.equal(typeof body.driveFolderConfigured, "boolean");
    assert.equal(typeof body.driveCredentialsConfigured, "boolean");
    assert.equal(typeof body.oauthClientConfigured, "boolean");
    assert.equal(body.private_key, undefined);
    assert.equal(body.encryptedRefreshToken, undefined);
  } finally {
    server.closeAllConnections?.();
    server.close();
  }
});

test("Protected /api/music endpoints reject unauthenticated callers with 401 and serve authorized callers", async () => {
  const realAuthApp = createApp();
  const unauthSrv = await startTestServer(realAuthApp);
  try {
    const r = await fetch(`${unauthSrv.baseUrl}/api/music`);
    assert.equal(r.status, 401);
  } finally {
    unauthSrv.server.closeAllConnections?.();
    unauthSrv.server.close();
  }

  const fakeDocs = [
    {
      id: "drv_song_1",
      data: () => ({
        title: "Midnight Echo",
        artist: "Arijit Singh",
        album: "Echoes",
        genre: "Romantic",
        language: "Hindi",
        fileFormat: "mp3",
        fileSizeBytes: 12,
        availabilityStatus: "available",
        downloadAllowed: true,
      }),
      ref: { update: async () => {} },
    },
  ];

  const mockDb = {
    collection(name) {
      return {
        where() { return this; },
        orderBy() { return this; },
        limit() { return this; },
        startAfter() { return this; },
        async get() { return { docs: fakeDocs, empty: false }; },
        doc(id) {
          return {
            async get() {
              if (name === "songs" && id === "drv_song_1") {
                return { exists: true, id, data: fakeDocs[0].data, ref: fakeDocs[0].ref };
              }
              if (name === "lyrics" && id === "drv_song_1") {
                return {
                  exists: true,
                  data: () => ({
                    songId: "drv_song_1",
                    lrcContent: "[00:01.00]Test line",
                    available: true,
                    sourceAttribution: "Zing Studio Catalog",
                  }),
                };
              }
              return { exists: false };
            },
          };
        },
      };
    },
  };

  const mockProvider = {
    async streamAudio({ rangeHeader, res }) {
      const payload = Buffer.from("HELLO_MP3_OK");
      if (rangeHeader) {
        res.writeHead(206, {
          "Content-Range": "bytes 0-4/12",
          "Content-Length": 5,
          "Content-Type": "audio/mpeg",
        });
        return Readable.from(payload.subarray(0, 5)).pipe(res);
      }
      res.writeHead(200, { "Content-Length": payload.length, "Content-Type": "audio/mpeg" });
      return Readable.from(payload).pipe(res);
    },
  };

  const authedApp = createApp({
    initFirebaseAdmin: () => ({ db: mockDb, auth: {} }),
    requireFirebaseAuth: (req, _res, next) => {
      req.user = { uid: "test-user" };
      next();
    },
    getAudioDeliveryProvider: () => mockProvider,
  });

  const { server, baseUrl } = await startTestServer(authedApp);
  try {
    const listRes = await fetch(`${baseUrl}/api/music`);
    assert.equal(listRes.status, 200);
    const listJson = await listRes.json();
    assert.equal(listJson.items.length, 1);
    assert.equal(listJson.items[0].title, "Midnight Echo");

    const invalidIdRes = await fetch(`${baseUrl}/api/music/bad$id`);
    assert.equal(invalidIdRes.status, 400);

    const detailRes = await fetch(`${baseUrl}/api/music/drv_song_1`);
    assert.equal(detailRes.status, 200);
    const detailJson = await detailRes.json();
    assert.equal(detailJson.artist, "Arijit Singh");

    const streamRes = await fetch(`${baseUrl}/api/music/drv_song_1/stream`, {
      headers: { Range: "bytes=0-4" },
    });
    assert.equal(streamRes.status, 206);
    assert.equal(streamRes.headers.get("content-range"), "bytes 0-4/12");
    assert.equal(await streamRes.text(), "HELLO");

    const lyricsRes = await fetch(`${baseUrl}/api/music/drv_song_1/lyrics`);
    assert.equal(lyricsRes.status, 200);
    const lyricsJson = await lyricsRes.json();
    assert.equal(lyricsJson.available, true);

    const dlRes = await fetch(`${baseUrl}/api/music/drv_song_1/download`);
    assert.equal(dlRes.status, 200);
    assert.equal(await dlRes.text(), "HELLO_MP3_OK");
  } finally {
    server.closeAllConnections?.();
    server.close();
  }
});

test("OAuth Drive connect, callback, folder listing/selection, disconnect, and invalid_grant detection work end-to-end", async () => {
  assert.equal(isInvalidGrantError({ response: { data: { error: "invalid_grant" } } }), true);
  const err401 = normalizeDriveError({ response: { status: 401 } }, "fallback");
  assert.match(err401.message, /reconnect|expired|revoked/i);

  const mockDb = {
    collection(name) {
      return {
        where() { return this; },
        limit() { return this; },
        async get() { return { docs: [], empty: false }; },
        doc(id) {
          return {
            async get() {
              if (name === "admins" && id === "u1") {
                return { exists: true, data: () => ({ role: "owner" }) };
              }
              if (name === "syncStatus" && id === "latest") {
                return {
                  exists: true,
                  data: () => ({
                    status: "idle",
                    totalTracks: 42,
                    lastSyncedAt: { _seconds: 1700000000 },
                    lastError: "",
                  }),
                };
              }
              if (name === "serverConfig" && id === "driveOAuth") {
                return {
                  exists: true,
                  data: () => ({
                    encryptedRefreshToken: "v1:iv:tag:cipher",
                    connectedEmail: "owner@gmail.com",
                    folderId: "1ZyrNHGH_gaKmqWkjwIDkr6p4OTDLieUD",
                    folderName: "Zing Music",
                    needsReconnect: false,
                  }),
                };
              }
              return { exists: false };
            },
          };
        },
      };
    },
  };

  const app = createApp({
    initFirebaseAdmin: () => ({ db: mockDb, auth: {} }),
    requireFirebaseAuth: (req, _res, next) => {
      req.user = { uid: "u1", email: "owner@gmail.com", name: "Owner" };
      next();
    },
    startDriveOAuthFlow: async ({ redirectUri }) => ({
      authUrl: "https://accounts.google.com/o/oauth2/v2/auth?state=abc",
      redirectUri,
      state: "abc",
    }),
    completeDriveOAuthCallback: async () => ({
      connectedEmail: "owner@gmail.com",
      connectedName: "Owner",
      folderId: "1ZyrNHGH_gaKmqWkjwIDkr6p4OTDLieUD",
      folderName: "Zing Music",
    }),
    listDriveFolders: async () => [
      { id: "1ZyrNHGH_gaKmqWkjwIDkr6p4OTDLieUD", name: "Zing Music", modifiedTime: "2026-01-01T00:00:00Z" },
    ],
    selectDriveFolder: async ({ folderIdOrUrl }) => ({
      folderId: extractDriveFolderId(folderIdOrUrl),
      folderName: "Zing Music",
    }),
    disconnectDriveOAuth: async () => ({ disconnected: true }),
  });

  const { server, baseUrl } = await startTestServer(app);
  try {
    const startRes = await fetch(`${baseUrl}/api/drive/connect/start`, { method: "POST" });
    assert.equal(startRes.status, 200);
    const startJson = await startRes.json();
    assert.ok(startJson.authUrl.startsWith("https://accounts.google.com"));

    const cbRes = await fetch(`${baseUrl}/api/drive/oauth/callback?code=4/ok&state=abc`);
    assert.equal(cbRes.status, 200);
    const cbHtml = await cbRes.text();
    assert.ok(cbHtml.includes("Google Drive Connected"));
    assert.ok(cbHtml.includes("zingmusic://drive-connected"));

    const foldersRes = await fetch(`${baseUrl}/api/drive/folders`);
    assert.equal(foldersRes.status, 200);
    const foldersJson = await foldersRes.json();
    assert.equal(foldersJson.folders[0].name, "Zing Music");

    const selectRes = await fetch(`${baseUrl}/api/drive/folder`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ folderId: "1ZyrNHGH_gaKmqWkjwIDkr6p4OTDLieUD" }),
    });
    assert.equal(selectRes.status, 200);
    const selectJson = await selectRes.json();
    assert.equal(selectJson.folderName, "Zing Music");

    const statusRes = await fetch(`${baseUrl}/api/cloud/status`);
    assert.equal(statusRes.status, 200);
    const statusJson = await statusRes.json();
    assert.equal(statusJson.driveConnectedEmail, "owner@gmail.com");
    assert.equal(statusJson.driveFolderName, "Zing Music");

    const discRes = await fetch(`${baseUrl}/api/drive/disconnect`, { method: "POST" });
    assert.equal(discRes.status, 200);
    const discJson = await discRes.json();
    assert.equal(discJson.disconnected, true);
  } finally {
    server.closeAllConnections?.();
    server.close();
  }
});
