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
      const projectId = process.env.FIREBASE_PROJECT_ID || "gen-lang-client-0832657216";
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
      "ai-studio-android-zingmusi-3cabe987-eb46-4081-bc25-7555f78b0de6";
    firestoreInstance = getFirestore(firebaseApp, databaseId);
  }
  return { auth: admin.auth(firebaseApp), db: firestoreInstance };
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
    const adminDoc = await db.collection("admins").doc(req.user.uid).get();
    if (!adminDoc.exists) {
      return res.status(403).json({ error: "Administrator access required" });
    }
    req.adminRole = adminDoc.data()?.role || "admin";
    return next();
  } catch (err) {
    return res.status(500).json({ error: "Authorization check failed" });
  }
}

module.exports = {
  initFirebaseAdmin,
  parseServiceAccountFromEnv,
  requireFirebaseAuth,
  requireAdminRole,
};
