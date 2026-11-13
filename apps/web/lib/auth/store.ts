"use client";

import { create } from "zustand";
import { assertAuthModeAllowed, AUTH_MODE } from "@/lib/firebase/config";

export interface AuthUser {
  uid: string;
  email: string | null;
  displayName: string | null;
  photoURL: string | null;
}

type Status = "loading" | "signedIn" | "signedOut";

interface AuthState {
  status: Status;
  user: AuthUser | null;
  error: string | null;
}

export const useAuth = create<AuthState>()(() => ({ status: "loading", user: null, error: null }));

// ------------------------------------------------------------------ mock backend

/** Mock mode: signed in by default; e2e tests sign out by setting this key. */
export const MOCK_SIGNED_OUT_KEY = "bc-mock-signed-out";
export const MOCK_USER: AuthUser = {
  uid: "mock-uid-0001",
  email: "student@example.com",
  displayName: "Vaibhav Porwal",
  photoURL: null,
};

function readMockSignedOut(): boolean {
  try {
    return window.localStorage.getItem(MOCK_SIGNED_OUT_KEY) === "1";
  } catch {
    return false;
  }
}

function writeMockSignedOut(v: boolean) {
  try {
    if (v) window.localStorage.setItem(MOCK_SIGNED_OUT_KEY, "1");
    else window.localStorage.removeItem(MOCK_SIGNED_OUT_KEY);
  } catch {
    /* storage unavailable: state still updates in memory */
  }
}

// ------------------------------------------------------------------ shared API

let started = false;

/** Start listening for auth state once (idempotent). Firebase loads lazily, only here. */
export function initAuth() {
  if (started || typeof window === "undefined") return;
  started = true;
  if (AUTH_MODE === "mock") {
    // A fake signed-in user must never reach a real API (DECISIONS #30).
    assertAuthModeAllowed(process.env.NEXT_PUBLIC_API_MOCKING !== "disabled");
    useAuth.setState(
      readMockSignedOut()
        ? { status: "signedOut", user: null }
        : { status: "signedIn", user: MOCK_USER },
    );
    return;
  }
  void import("./firebase-backend").then(({ listen }) =>
    listen((user) =>
      useAuth.setState({ status: user ? "signedIn" : "signedOut", user, error: null }),
    ),
  );
}

export class SignInError extends Error {
  constructor(
    readonly code: string,
    message: string,
  ) {
    super(message);
  }
}

export async function signInWithGoogle(): Promise<void> {
  useAuth.setState({ error: null });
  if (AUTH_MODE === "mock") {
    writeMockSignedOut(false);
    useAuth.setState({ status: "signedIn", user: MOCK_USER });
    return;
  }
  const { signIn } = await import("./firebase-backend");
  await signIn();
}

export async function signOut(): Promise<void> {
  if (AUTH_MODE === "mock") {
    writeMockSignedOut(true);
    useAuth.setState({ status: "signedOut", user: null });
    return;
  }
  const { signOutFirebase } = await import("./firebase-backend");
  await signOutFirebase();
}

/** Firebase ID token for the Authorization header (null when signed out). */
export async function getIdToken(): Promise<string | null> {
  if (AUTH_MODE === "mock") {
    return typeof window !== "undefined" && readMockSignedOut() ? null : "mock-id-token";
  }
  const { idToken } = await import("./firebase-backend");
  return idToken();
}

/** App Check token for the X-Firebase-AppCheck header. */
export async function getAppCheckToken(): Promise<string | null> {
  if (AUTH_MODE === "mock") return "mock-app-check-token";
  const { appCheckToken } = await import("@/lib/firebase/client");
  return appCheckToken();
}

/**
 * Only same-site paths inside the app are allowed after sign-in, so `?next=` can't be
 * used as an open redirect (e.g. `//evil.example` or `https://evil.example`).
 */
export function safeNext(next: string | null | undefined): string {
  if (!next || !next.startsWith("/") || next.startsWith("//") || next.includes("\\")) return "/app";
  try {
    const u = new URL(next, "https://burncheck.invalid");
    if (u.origin !== "https://burncheck.invalid") return "/app";
    if (!/^\/(app|admin|connect)(\/|$)/.test(u.pathname)) return "/app";
    return `${u.pathname}${u.search}`;
  } catch {
    return "/app";
  }
}
