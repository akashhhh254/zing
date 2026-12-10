const { getDriveClient } = require("./driveSync");

const MIME_BY_FORMAT = {
  mp3: "audio/mpeg",
  m4a: "audio/mp4",
  aac: "audio/aac",
  flac: "audio/flac",
  wav: "audio/wav",
  ogg: "audio/ogg",
  opus: "audio/opus",
};

const DEFAULT_MAX_STREAM_CHUNK_BYTES = 3 * 1024 * 1024;

function parseHttpRange(rangeHeader, totalSize) {
  if (!rangeHeader || typeof rangeHeader !== "string" || totalSize <= 0) {
    return null;
  }
  const match = /^bytes=(\d*)-(\d*)$/i.exec(rangeHeader.trim());
  if (!match || (!match[1] && !match[2])) {
    return { invalid: true };
  }
  let start;
  let end;
  if (!match[1] && match[2]) {
    // Suffix byte range: bytes=-500
    const suffixLen = parseInt(match[2], 10);
    if (suffixLen <= 0) return { invalid: true };
    start = Math.max(totalSize - suffixLen, 0);
    end = totalSize - 1;
  } else {
    start = parseInt(match[1], 10);
    end = match[2] ? Math.min(parseInt(match[2], 10), totalSize - 1) : totalSize - 1;
  }

  if (Number.isNaN(start) || Number.isNaN(end) || start < 0 || start >= totalSize || start > end) {
    return { invalid: true };
  }
  return { invalid: false, start, end, chunkSize: end - start + 1 };
}

class GoogleDriveDeliveryProvider {
  async streamAudio({ song, rangeHeader, res, asDownload = false }) {
    if (!song?.driveFileId) {
      return res.status(404).json({ error: "Drive file reference missing for track" });
    }
    const drive = await getDriveClient();
    let totalSize = Number(song.fileSizeBytes || 0);
    if (totalSize <= 0) {
      const metaRes = await drive.files.get({
        fileId: song.driveFileId,
        fields: "size,mimeType,trashed",
        supportsAllDrives: true,
      });
      if (metaRes.data?.trashed) {
        return res.status(404).json({ error: "Track is no longer available in Drive" });
      }
      totalSize = Number(metaRes.data?.size || 0);
    }

    const parsedChunkLimit = Number.parseInt(
      process.env.MAX_STREAM_CHUNK_BYTES || String(DEFAULT_MAX_STREAM_CHUNK_BYTES),
      10
    );
    const maxChunkBytes = Math.max(
      256 * 1024,
      Number.isFinite(parsedChunkLimit) ? parsedChunkLimit : DEFAULT_MAX_STREAM_CHUNK_BYTES
    );

    const contentType = MIME_BY_FORMAT[(song.fileFormat || "mp3").toLowerCase()] || "audio/mpeg";
    const parsedRange = parseHttpRange(rangeHeader, totalSize);

    if (parsedRange?.invalid) {
      return res.status(416).set("Content-Range", `bytes */${totalSize}`).end();
    }

    const safeName = `${song.title || "track"}.${song.fileFormat || "mp3"}`.replace(/[^\w.\- ]/g, "_");

    const effectiveRange = parsedRange
      ? {
          start: parsedRange.start,
          end: Math.min(parsedRange.end, parsedRange.start + maxChunkBytes - 1),
        }
      : totalSize > maxChunkBytes
        ? {
            start: 0,
            end: maxChunkBytes - 1,
          }
        : null;

    if (effectiveRange) {
      const { start, end } = effectiveRange;
      const chunkSize = end - start + 1;
      const driveRes = await drive.files.get(
        { fileId: song.driveFileId, alt: "media", supportsAllDrives: true },
        {
          responseType: "stream",
          headers: { Range: `bytes=${start}-${end}` },
        }
      );

      const headers = {
        "Content-Range": `bytes ${start}-${end}/${totalSize}`,
        "Accept-Ranges": "bytes",
        "Content-Length": chunkSize,
        "Content-Type": contentType,
        "Cache-Control": "private, max-age=300",
      };
      if (asDownload) {
        headers["Content-Disposition"] = `attachment; filename="${safeName}"`;
      }

      res.writeHead(206, headers);
      return pipeDriveStream(driveRes.data, res);
    }

    const driveRes = await drive.files.get(
      { fileId: song.driveFileId, alt: "media", supportsAllDrives: true },
      { responseType: "stream" }
    );
    const headers = {
      "Content-Type": contentType,
      "Accept-Ranges": "bytes",
      "Cache-Control": "private, max-age=300",
    };
    if (totalSize > 0) headers["Content-Length"] = totalSize;
    if (asDownload) {
      headers["Content-Disposition"] = `attachment; filename="${safeName}"`;
    }
    res.writeHead(200, headers);
    return pipeDriveStream(driveRes.data, res);
  }
}

function pipeDriveStream(upstream, res) {
  res.on("close", () => {
    if (!upstream.destroyed) upstream.destroy();
  });
  upstream.on("error", () => {
    if (!res.headersSent) {
      res.status(502).json({ error: "Upstream audio stream interrupted" });
    } else if (!res.writableEnded) {
      res.end();
    }
  });
  return upstream.pipe(res);
}

class CdnObjectStorageDeliveryProvider {
  constructor(cdnBaseUrl) {
    this.cdnBaseUrl = cdnBaseUrl.replace(/\/$/, "");
  }

  async streamAudio({ song, res }) {
    return res.redirect(302, `${this.cdnBaseUrl}/${song.driveFileId}.${song.fileFormat || "mp3"}`);
  }
}

function getAudioDeliveryProvider() {
  if (process.env.AUDIO_DELIVERY_MODE === "cdn" && process.env.CDN_BASE_URL) {
    return new CdnObjectStorageDeliveryProvider(process.env.CDN_BASE_URL);
  }
  return new GoogleDriveDeliveryProvider();
}

module.exports = {
  getAudioDeliveryProvider,
  GoogleDriveDeliveryProvider,
  CdnObjectStorageDeliveryProvider,
  parseHttpRange,
  MIME_BY_FORMAT,
};
