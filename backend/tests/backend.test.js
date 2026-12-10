const test = require("node:test");
const assert = require("node:assert/strict");
const http = require("node:http");
const { Readable } = require("node:stream");

const { extractDriveFolderId, sanitizeSongId } = require("../src/driveSync");
const { detectLanguage, parseFilenameFallback } = require("../src/metadataExtractor");
const { parseHttpRange } = require("../src/audioDelivery");
const { createApp, getHealthPayload } = require("../src/server");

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
    assert.equal(body.private_key, undefined);
  } finally {
    server.closeAllConnections?.();
    server.close();
  }
});

test("Protected /api/music endpoints reject unauthenticated callers with 401 and serve authorized callers", async () => {
  // 1. Real auth middleware behavior without token -> 401
  const realAuthApp = createApp();
  const unauthSrv = await startTestServer(realAuthApp);
  try {
    const r = await fetch(`${unauthSrv.baseUrl}/api/music`);
    assert.equal(r.status, 401);
  } finally {
    unauthSrv.server.closeAllConnections?.();
    unauthSrv.server.close();
  }

  // 2. Stubbed verified auth + Firestore + streaming provider to verify routing, validation, and 206 streaming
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
        async get() { return { docs: fakeDocs }; },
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

test("GET /api/music supports index-free language/genre/q filtering, createdAt sorting, and cursor pagination", async () => {
  const docs = [
    {
      id: "drv_s1",
      data: () => ({
        title: "Alpha Beat",
        artist: "Artist A",
        album: "Vol 1",
        genre: "Pop",
        language: "English",
        availabilityStatus: "available",
        createdAt: { _seconds: 100 },
      }),
    },
    {
      id: "drv_s2",
      data: () => ({
        title: "Kesariya Night",
        artist: "Arijit Singh",
        album: "Brahmastra",
        genre: "Romantic",
        language: "Hindi",
        availabilityStatus: "available",
        createdAt: { _seconds: 300 },
      }),
    },
    {
      id: "drv_s3",
      data: () => ({
        title: "Sufi Soul",
        artist: "Arijit Singh",
        album: "Acoustic",
        genre: "Acoustic",
        language: "Hindi",
        availabilityStatus: "available",
        createdAt: { _seconds: 200 },
      }),
    },
  ];

  const mockDb = {
    collection() {
      return {
        where() { return this; },
        orderBy() {
          throw new Error("Composite index orderBy must not be called");
        },
        async get() { return { docs }; },
      };
    },
  };

  const app = createApp({
    initFirebaseAdmin: () => ({ db: mockDb, auth: {} }),
    requireFirebaseAuth: (req, _res, next) => {
      req.user = { uid: "test-user" };
      next();
    },
  });

  const { server, baseUrl } = await startTestServer(app);
  try {
    const page1Res = await fetch(`${baseUrl}/api/music?limit=2`);
    assert.equal(page1Res.status, 200);
    const page1 = await page1Res.json();
    assert.deepEqual(
      page1.items.map((i) => i.id),
      ["drv_s2", "drv_s3"]
    );
    assert.equal(page1.nextCursor, "drv_s3");

    const page2Res = await fetch(`${baseUrl}/api/music?limit=2&cursor=${page1.nextCursor}`);
    assert.equal(page2Res.status, 200);
    const page2 = await page2Res.json();
    assert.deepEqual(
      page2.items.map((i) => i.id),
      ["drv_s1"]
    );
    assert.equal(page2.nextCursor, null);

    const filteredRes = await fetch(`${baseUrl}/api/music?language=hindi&q=sufi`);
    assert.equal(filteredRes.status, 200);
    const filtered = await filteredRes.json();
    assert.deepEqual(
      filtered.items.map((i) => i.id),
      ["drv_s3"]
    );
  } finally {
    server.closeAllConnections?.();
    server.close();
  }
});
