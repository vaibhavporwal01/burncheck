"use client";

import { initializeApp, type FirebaseApp } from "firebase/app";
import {
  initializeAppCheck,
  ReCaptchaEnterpriseProvider,
  getToken as getAppCheckToken,
  type AppCheck,
} from "firebase/app-check";
import {
  browserPopupRedirectResolver,
  indexedDBLocalPersistence,
  initializeAuth,
  type Auth,
} from "firebase/auth";
import { readFirebaseConfig } from "./config";

interface FirebaseClients {
  app: FirebaseApp;
  auth: Auth;
  appCheck: AppCheck;
}

let clients: FirebaseClients | null = null;

/** Browser-only, created once. */
export function getFirebase(): FirebaseClients {
  if (typeof window === "undefined") throw new Error("Firebase is browser-only in this app");
  if (clients) return clients;

  const cfg = readFirebaseConfig();
  const app = initializeApp({
    apiKey: cfg.apiKey,
    authDomain: cfg.authDomain,
    projectId: cfg.projectId,
    storageBucket: cfg.storageBucket,
    messagingSenderId: cfg.messagingSenderId,
    appId: cfg.appId,
  });

  // App Check debug provider: development builds only, and only when explicitly asked
  // for (SPEC loophole 18). CI fails if a production bundle assigns this flag.
  if (process.env.NODE_ENV === "development" && process.env.NEXT_PUBLIC_APPCHECK_DEBUG === "true") {
    (self as unknown as { FIREBASE_APPCHECK_DEBUG_TOKEN?: boolean }).FIREBASE_APPCHECK_DEBUG_TOKEN =
      true;
  }

  // Tokens are sent with every API call. Enforcement is OFF in the Firebase console until
  // the API verifies them (prompt 11).
  const appCheck = initializeAppCheck(app, {
    provider: new ReCaptchaEnterpriseProvider(cfg.recaptchaSiteKey),
    isTokenAutoRefreshEnabled: true,
  });

  const auth = initializeAuth(app, {
    persistence: indexedDBLocalPersistence,
    popupRedirectResolver: browserPopupRedirectResolver,
  });

  clients = { app, auth, appCheck };
  return clients;
}

/** App Check token for the X-Firebase-AppCheck header, or null if attestation failed. */
export async function appCheckToken(): Promise<string | null> {
  try {
    return (await getAppCheckToken(getFirebase().appCheck)).token;
  } catch {
    return null;
  }
}
