# Zing Music Backend

Node.js Express backend connecting your personal Google Drive music folder to the Zing Music Android app using Google OAuth 2.0 (`drive.readonly`), Firebase Auth, and Cloud Firestore.

## Entry Point & Commands

- **Entry point**: `src/server.js`
- **Start server**: `npm start` (listens on `0.0.0.0:${PORT:-8080}`)
- **Trigger full Drive sync**: `npm run sync`
- **Syntax check**: `npm run lint`
- **Run backend unit & route tests**: `npm test`

## API Endpoints

- `GET /health` (and `/api/health`) — Public readiness & Drive connection status
- `POST /api/auth/verify` / `GET /api/auth/me` — Verify Firebase ID token & owner/admin flags
- `GET /api/cloud/status` / `GET /api/drive/status` — Authenticated Google Drive connection & sync state
- `POST /api/drive/connect/start` — Start one-time Google OAuth 2.0 (`drive.readonly`) authorization
- `GET /api/drive/oauth/callback` — Exchange OAuth code, encrypt & persist refresh token on the server
- `POST /api/drive/disconnect` — Revoke & disconnect the linked Google Drive account
- `GET /api/drive/folders` / `POST /api/drive/folder` — List Drive folders and select the music folder
- `GET /api/music` (and `/api/catalog`, `/api/cloud/tracks`) — Paginated catalog (`limit`, `cursor`, `language`, `genre`, `q`)
- `GET /api/music/:id` — Single track metadata
- `GET /api/music/:id/artwork` (and `/api/artwork/:id`) — Embedded or companion album artwork
- `GET /api/music/:id/stream` (and `/api/stream/:id`) — Full-track HTTP `206 Partial Content` Range streaming
- `GET /api/music/:id/lyrics` (and `/api/lyrics/:id`) — Synchronized `.lrc` lyrics
- `GET /api/music/:id/download` (and `/api/download/:id`) — Resumable offline download
- `POST /api/admin/sync` (and `/api/cloud/sync`), `GET /api/admin/sync-status`, `PATCH /api/admin/songs/:id` — Owner/admin sync & metadata curation

## Automatic Google Drive Setup (No Service Account or Manual Refresh Token Needed)

1. Enable **Google Drive API** in Google Cloud project `gen-lang-client-0249300905`.
2. Deploy `/backend/` to Cloud Run, Render, or Railway with only your OAuth Client credentials:
   - `GOOGLE_DRIVE_CLIENT_ID`
   - `GOOGLE_DRIVE_CLIENT_SECRET`
   (`FIREBASE_PROJECT_ID` and `FIRESTORE_DATABASE_ID` default automatically; `CDN_BASE_URL`, `ALLOWED_ORIGINS`, `DRIVE_MUSIC_FOLDER_ID`, and `GOOGLE_SERVICE_ACCOUNT_JSON_BASE64` are optional).
3. Add `<your-backend-url>/api/drive/oauth/callback` to **Authorized redirect URIs** in Google Cloud Console.
4. Set `ZING_BACKEND_URL` in **AI Studio Secrets** to your deployed backend URL.
5. Open Zing Music -> **Settings** -> tap **Connect Google Drive**, pick your Drive folder in-app, and tap **Sync Now**. Refresh tokens are encrypted (`AES-256-GCM`) and rotated automatically on the backend.
