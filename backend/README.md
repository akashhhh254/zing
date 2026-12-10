# Zing Music Backend

Node.js Express backend connecting your personal Google Drive **"Zing Music"** folder to the Zing Music Android app using Firebase Auth and Cloud Firestore.

## Entry Point & Commands

- **Entry point**: `src/server.js`
- **Start server**: `npm start` (listens on `0.0.0.0:${PORT:-8080}`)
- **Trigger full Drive sync**: `npm run sync`
- **Syntax check**: `npm run lint`
- **Run backend unit & route tests**: `npm test`

## API Endpoints

- `GET /health` (and `/api/health`) — Public readiness & configuration status
- `GET /api/music` (and `/api/catalog`) — Paginated catalog (`limit`, `cursor`, `language`, `genre`, `q`)
- `GET /api/music/:id` — Single track metadata
- `GET /api/music/:id/stream` (and `/api/stream/:id`) — Full-track HTTP `206 Partial Content` Range streaming
- `GET /api/music/:id/lyrics` (and `/api/lyrics/:id`) — Synchronized `.lrc` lyrics
- `GET /api/music/:id/download` (and `/api/download/:id`) — Resumable offline download
- `POST /api/admin/sync`, `GET /api/admin/sync-status`, `PATCH /api/admin/songs/:id` — Admin-only endpoints gated by `/admins/{uid}` in Firestore

## Google Drive Setup

1. Enable **Google Drive API** in Google Cloud project `gen-lang-client-0832657216`.
2. Create a Service Account, download its JSON key, and base64-encode it:
   `base64 -w 0 service-account.json` (macOS: `base64 -i service-account.json | tr -d '\n'`)
3. Open your Google Drive **"Zing Music"** folder -> **Share** -> invite the Service Account email (`...@gen-lang-client-0832657216.iam.gserviceaccount.com`) as **Viewer**. Keep the folder private!
4. Set `DRIVE_MUSIC_FOLDER_ID` and `GOOGLE_SERVICE_ACCOUNT_JSON_BASE64` in `backend/.env` (local) or your hosting provider's environment variables.
5. Deploy `/backend/` to Cloud Run, Render, or Railway, copy the live HTTPS URL, and set `ZING_BACKEND_URL` in **AI Studio Secrets**.
