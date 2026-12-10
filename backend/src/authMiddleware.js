const crypto = require("node:crypto");
const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");

let firebaseApp = null;
let firestoreInstance = null;

function parseServiceAccountFromEnv() {
  const b64 = (process.env.GOOGLE_SERVICE_ACCOUNT_JSON_BASE64 || "").trim();
  if (!b64) return null;
  const jsonStr = Buffer.from(b64, "base64").toString("utf8");
  return JSON.parse(jsonStr);
}

function initFirebaseAdmin() {
  if (!firebaseApp) {
    if (admin.apps.length > 0) {
      firebaseApp = admin.app();
    } else {
      const projectId = process.env.FIREBASE_PROJECT_ID || "gen-lang-client-0249300905";
      const serviceAccount = parseServiceAccountFromEnv();
      const credential = serviceAccount
        ? admin.credential.cert(serviceAccount)
        : admin.credential.applicationDefault();
      firebaseApp = admin.initializeApp({ credential, projectId });
    }
  }
  if (!firestoreInstance) {
    const databaseId =
      process.env.FIRESTORE_DATABASE_ID ||
      "ai-studio-android-zing-3703a86c-4daf-487b-9bdd-b90b203995c5";
    firestoreInstance = getFirestore(firebaseApp, databaseId);
  }
  return { auth: admin.auth(firebaseApp), db: firestoreInstance };
}

function getTokenEncryptionKey() {
  const seed = (
    process.env.DRIVE_TOKEN_ENCRYPTION_KEY ||
    process.env.GOOGLE_DRIVE_CLIENT_SECRET ||
    ""
  ).trim();
  if (!seed) {
    throw new Error(
      "Backend OAuth token encryption key is unavailable. Set GOOGLE_DRIVE_CLIENT_SECRET or DRIVE_TOKEN_ENCRYPTION_KEY."
    );
  }
  return crypto.createHash("sha256").update(`zing-drive-oauth:${seed}`).digest();
}

function encryptSecret(plaintext) {
  const value = String(plaintext || "");
  if (!value) return "";
  const key = getTokenEncryptionKey();
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv("aes-256-gcm", key, iv);
  const encrypted = Buffer.concat([cipher.update(value, "utf8"), cipher.final()]);
  const tag = cipher.getAuthTag();
  return `v1:${iv.toString("base64")}:${tag.toString("base64")}:${encrypted.toString("base64")}`;
}

function decryptSecret(payload) {
  if (!payload || typeof payload !== "string") return "";
  const parts = payload.split(":");
  if (parts.length !== 4 || parts[0] !== "v1") {
    throw new Error("Stored Drive OAuth token format is invalid.");
  }
  const key = getTokenEncryptionKey();
  const iv = Buffer.from(parts[1], "base64");
  const tag = Buffer.from(parts[2], "base64");
  const encrypted = Buffer.from(parts[3], "base64");
  const decipher = crypto.createDecipheriv("aes-256-gcm", key, iv);
  decipher.setAuthTag(tag);
  return Buffer.concat([decipher.update(encrypted), decipher.final()]).toString("utf8");
}

async function getStoredDriveOAuthConfig(db) {
  if (!db) return null;
  try {
    const snap = await db.collection("serverConfig").doc("driveOAuth").get();
    if (!snap?.exists) return null;
    const data = snap.data() || {};
    return {
      encryptedRefreshToken: String(data.encryptedRefreshToken || ""),
      connectedEmail: String(data.connectedEmail || ""),
      connectedName: String(data.connectedName || ""),
      connectedByUid: String(data.connectedByUid || ""),
      folderId: String(data.folderId || ""),
      folderName: String(data.folderName || ""),
      needsReconnect: Boolean(data.needsReconnect),
      lastError: String(data.lastError || ""),
      updatedAt: data.updatedAt || null,
    };
  } catch {
    return null;
  }
}

async function saveStoredDriveOAuthConfig(db, updates) {
  if (!db) return;
  await db
    .collection("serverConfig")
    .doc("driveOAuth")
    .set(
      {
        ...updates,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
}

async function clearStoredDriveOAuthConfig(db) {
  if (!db) return;
  await db
    .collection("serverConfig")
    .doc("driveOAuth")
    .set(
      {
        encryptedRefreshToken: "",
        connectedEmail: "",
        connectedName: "",
        needsReconnect: false,
        lastError: "",
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
}

function getDriveAuthStatus(storedConfig = null) {
  const clientId = (process.env.GOOGLE_DRIVE_CLIENT_ID || "").trim();
  const clientSecret = (process.env.GOOGLE_DRIVE_CLIENT_SECRET || "").trim();
  const oauthClientConfigured = Boolean(clientId && clientSecret);
  const envRefreshToken = (process.env.GOOGLE_DRIVE_REFRESH_TOKEN || "").trim();
  const storedTokenPresent = Boolean(storedConfig?.encryptedRefreshToken);
  const needsReconnect = Boolean(storedConfig?.needsReconnect);

  const hasOAuthEnv = Boolean(oauthClientConfigured && envRefreshToken);
  const hasOAuthStored = Boolean(oauthClientConfigured && storedTokenPresent && !needsReconnect);
  const hasServiceAccount = Boolean((process.env.GOOGLE_SERVICE_ACCOUNT_JSON_BASE64 || "").trim());
  const hasAdc = Boolean((process.env.GOOGLE_APPLICATION_CREDENTIALS || "").trim());

  const driveAuthMode = hasOAuthStored
    ? "oauth2"
    : hasOAuthEnv
      ? "oauth2"
      : oauthClientConfigured && needsReconnect
        ? "oauth2_needs_reconnect"
        : hasServiceAccount
          ? "service_account"
          : hasAdc
            ? "adc"
            : oauthClientConfigured
              ? "oauth2_pending"
              : "none";

  return {
    driveAuthMode,
    oauthClientConfigured,
    driveCredentialsConfigured: hasOAuthStored || hasOAuthEnv || hasServiceAccount || hasAdc,
    connectedEmail: storedConfig?.connectedEmail || "",
    needsReconnect,
  };
}

async function isOwnerOrAdminUser(db, user) {
  if (!user?.uid) return { allowed: false, role: null };
  const adminRef = db.collection("admins").doc(user.uid);
  const adminDoc = await adminRef.get();
  if (adminDoc?.exists) {
    return { allowed: true, role: adminDoc.data()?.role || "admin" };
  }

  // Bootstrap the very first verified user as the library owner if no admin exists yet
  const ownerEmail = (process.env.ADMIN_OWNER_EMAIL || "").trim().toLowerCase();
  if (ownerEmail) {
    if ((user.email || "").trim().toLowerCase() !== ownerEmail) {
      return { allowed: false, role: null };
    }
  }
  const existingAdmins = await db.collection("admins").limit(1).get();
  if (existingAdmins && existingAdmins.empty && user.email_verified !== false) {
    await adminRef.set({
      userId: user.uid,
      email: user.email || "",
      role: "owner",
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return { allowed: true, role: "owner" };
  }
  return { allowed: false, role: null };
}

async function requireFirebaseAuth(req, res, next) {
  try {
    const header = req.headers.authorization || "";
    if (!header.startsWith("Bearer ")) {
      return res.status(401).json({ error: "Authorization token required" });
    }
    const idToken = header.slice(7).trim();
    if (!idToken) {
      return res.status(401).json({ error: "Invalid authorization token" });
    }
    const { auth } = initFirebaseAdmin();
    const decoded = await auth.verifyIdToken(idToken, true);
    req.user = decoded;
    return next();
  } catch (err) {
    return res.status(401).json({ error: "Authentication failed" });
  }
}

async function requireAdminRole(req, res, next) {
  try {
    if (!req.user?.uid) {
      return res.status(401).json({ error: "Authentication required" });
    }
    const { db } = initFirebaseAdmin();
    const check = await isOwnerOrAdminUser(db, req.user);
    if (!check.allowed) {
      return res.status(403).json({ error: "Administrator access required" });
    }
    req.adminRole = check.role;
    return next();
  } catch (err) {
    return res.status(500).json({ error: "Authorization check failed" });
  }
}

module.exports = {
  initFirebaseAdmin,
  parseServiceAccountFromEnv,
  encryptSecret,
  decryptSecret,
  getStoredDriveOAuthConfig,
  saveStoredDriveOAuthConfig,
  clearStoredDriveOAuthConfig,
  getDriveAuthStatus,
  isOwnerOrAdminUser,
  requireFirebaseAuth,
  requireAdminRole,
};
