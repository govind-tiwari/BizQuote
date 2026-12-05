import admin from "firebase-admin";
import { getFirestore } from "firebase-admin/firestore";

import httpRouterModule from "../src/httpRouter.js";
import paymentServiceModule from "../src/paymentService.js";
import firestoreStoreModule from "../src/firestoreStore.js";

const { createHttpHandler } = httpRouterModule;
const { createPaymentService } = paymentServiceModule;
const { createFirestorePaymentStore } = firestoreStoreModule;

export const DEFAULT_DATABASE_ID =
  "ai-studio-android-bizquote-1f2701de-e927-414e-ba9f-8cc50ceb2086";

export const config = {
  api: {
    bodyParser: false,
  },
  maxDuration: 10,
};

/**
 * Lazily initializes firebase-admin once per warm serverless instance.
 * Uses FIREBASE_SERVICE_ACCOUNT JSON when set, otherwise falls back to Application Default Credentials.
 */
export function ensureFirebaseAdmin(adminSdk = admin, env = process.env) {
  if (!adminSdk.apps.length) {
    const rawServiceAccount = (env.FIREBASE_SERVICE_ACCOUNT || "").trim();
    if (rawServiceAccount) {
      const parsed = JSON.parse(rawServiceAccount);
      if (parsed && typeof parsed.private_key === "string") {
        parsed.private_key = parsed.private_key.replace(/\\n/g, "\n");
      }
      adminSdk.initializeApp({
        credential: adminSdk.credential.cert(parsed),
      });
    } else {
      adminSdk.initializeApp({
        credential: adminSdk.credential.applicationDefault(),
      });
    }
  }
  return adminSdk.app();
}

/**
 * Reads the exact raw bytes from an IncomingMessage / Readable stream.
 * Essential for Razorpay HMAC-SHA256 webhook signature verification.
 */
export async function readRawBody(req) {
  if (Buffer.isBuffer(req.rawBody)) {
    return req.rawBody;
  }
  if (typeof req.rawBody === "string") {
    return Buffer.from(req.rawBody, "utf8");
  }
  const method = String(req.method || "GET").toUpperCase();
  if (method === "GET" || method === "HEAD" || method === "OPTIONS") {
    return Buffer.alloc(0);
  }
  if (typeof req[Symbol.asyncIterator] !== "function") {
    return Buffer.alloc(0);
  }
  const chunks = [];
  for await (const chunk of req) {
    chunks.push(Buffer.isBuffer(chunk) ? chunk : Buffer.from(String(chunk), "utf8"));
  }
  return Buffer.concat(chunks);
}

function setHeaderSafe(res, name, value) {
  if (typeof res.setHeader === "function") {
    res.setHeader(name, value);
  } else if (typeof res.set === "function") {
    res.set(name, value);
  }
}

function applyCorsHeaders(res) {
  setHeaderSafe(res, "Access-Control-Allow-Origin", "*");
  setHeaderSafe(res, "Access-Control-Allow-Methods", "GET, POST, OPTIONS");
  setHeaderSafe(
    res,
    "Access-Control-Allow-Headers",
    "Content-Type, Authorization, X-Razorpay-Signature, X-Razorpay-Event-Id"
  );
}

function normalizeResponse(res) {
  if (typeof res.status === "function" && typeof res.json === "function") {
    if (typeof res.set !== "function" && typeof res.setHeader === "function") {
      return {
        set(name, value) {
          res.setHeader(name, value);
          return this;
        },
        status(code) {
          res.status(code);
          return this;
        },
        json(payload) {
          return res.json(payload);
        },
        send(payload) {
          if (typeof res.send === "function") {
            return res.send(payload);
          }
          res.end(payload);
          return res;
        },
      };
    }
    return res;
  }

  // Fallback shim for raw Node http.ServerResponse
  return {
    set(name, value) {
      setHeaderSafe(res, name, value);
      return this;
    },
    status(code) {
      res.statusCode = code;
      return this;
    },
    json(payload) {
      setHeaderSafe(res, "Content-Type", "application/json; charset=utf-8");
      res.end(JSON.stringify(payload));
      return res;
    },
    send(payload) {
      res.end(payload === undefined || payload === null ? "" : String(payload));
      return res;
    },
  };
}

function extractPathname(urlValue) {
  try {
    return new URL(String(urlValue || "/"), "https://localhost").pathname;
  } catch (_) {
    return String(urlValue || "/").split("?")[0] || "/";
  }
}

/**
 * Factory for the Vercel Node serverless adapter. Supports dependency injection for local smoke tests.
 */
export function createVercelHandler({
  adminSdk = admin,
  getFirestoreImpl = getFirestore,
  store = null,
  verifyIdToken = null,
  razorpayClient = null,
  env = process.env,
  nowMs,
} = {}) {
  let cachedRuntime = null;

  function getRuntime() {
    if (cachedRuntime) {
      return cachedRuntime;
    }

    let resolvedStore = store;
    let resolvedVerifyIdToken = verifyIdToken;

    if (!resolvedStore || !resolvedVerifyIdToken) {
      const app = ensureFirebaseAdmin(adminSdk, env);
      if (!resolvedStore) {
        const databaseId = (env.FIRESTORE_DATABASE_ID || "").trim() || DEFAULT_DATABASE_ID;
        const db = getFirestoreImpl(app, databaseId);
        resolvedStore = createFirestorePaymentStore(db);
      }
      if (!resolvedVerifyIdToken) {
        resolvedVerifyIdToken = (token) => app.auth().verifyIdToken(token);
      }
    }

    const paymentService = createPaymentService({
      config: {
        razorpayKeyId: (env.RAZORPAY_KEY_ID || "").trim(),
        razorpayKeySecret: (env.RAZORPAY_KEY_SECRET || "").trim(),
        razorpayWebhookSecret: (env.RAZORPAY_WEBHOOK_SECRET || "").trim(),
      },
      store: resolvedStore,
      razorpayClient,
      ...(nowMs ? { nowMs } : {}),
    });

    const httpHandler = createHttpHandler({
      paymentService,
      verifyIdToken: resolvedVerifyIdToken,
    });

    cachedRuntime = { httpHandler };
    return cachedRuntime;
  }

  return async function vercelPaymentHandler(req, res) {
    applyCorsHeaders(res);
    const normalizedRes = normalizeResponse(res);

    const pathname = extractPathname(req.url);
    const rawBuffer = await readRawBody(req);
    const rawText = rawBuffer.toString("utf8");

    try {
      req.rawBody = rawText;
      req.path = pathname;
    } catch (_) {
      // Ignore if IncomingMessage properties are non-writable
    }

    // Pass a clean request facade so Vercel's lazy req.body getter is never triggered after draining the stream
    const adaptedReq = {
      method: req.method,
      url: req.url,
      path: pathname,
      headers: req.headers || {},
      rawBody: rawBuffer,
      body: rawText,
    };

    try {
      const { httpHandler } = getRuntime();
      return await httpHandler(adaptedReq, normalizedRes);
    } catch (_) {
      return normalizedRes.status(500).json({
        error: {
          code: "INTERNAL_SERVER_ERROR",
          message: "Payment backend initialization failed.",
        },
      });
    }
  };
}

let defaultHandler = null;

export default async function handler(req, res) {
  if (!defaultHandler) {
    defaultHandler = createVercelHandler();
  }
  return defaultHandler(req, res);
}
