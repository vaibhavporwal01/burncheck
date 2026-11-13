"use client";

import {
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signInWithRedirect,
  signOut,
  type User,
} from "firebase/auth";
import { getFirebase } from "@/lib/firebase/client";
import { SignInError, type AuthUser } from "./store";

function toAuthUser(u: User): AuthUser {
  return { uid: u.uid, email: u.email, displayName: u.displayName, photoURL: u.photoURL };
}

export function listen(onChange: (user: AuthUser | null) => void) {
  return onAuthStateChanged(getFirebase().auth, (u) => onChange(u ? toAuthUser(u) : null));
}

const MESSAGES: Record<string, string> = {
  "auth/popup-closed-by-user": "Sign-in was cancelled. Try again when you're ready.",
  "auth/cancelled-popup-request": "Sign-in was cancelled. Try again when you're ready.",
  "auth/network-request-failed": "Couldn't reach Google. Check your connection and try again.",
  "auth/unauthorized-domain": "This site isn't allowed to sign in yet. Contact the BurnCheck team.",
  "auth/user-disabled": "This account has been disabled.",
  "auth/too-many-requests": "Too many attempts. Wait a minute and try again.",
};

export async function signIn() {
  const { auth } = getFirebase();
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });
  try {
    await signInWithPopup(auth, provider);
  } catch (err) {
    const code = (err as { code?: string }).code ?? "unknown";
    // Popups are often blocked (Safari, strict settings): fall back to a full redirect.
    if (
      code === "auth/popup-blocked" ||
      code === "auth/operation-not-supported-in-this-environment"
    ) {
      await signInWithRedirect(auth, provider);
      return;
    }
    throw new SignInError(code, MESSAGES[code] ?? "Couldn't sign in. Try again.");
  }
}

export async function signOutFirebase() {
  await signOut(getFirebase().auth);
}

export async function idToken(): Promise<string | null> {
  const user = getFirebase().auth.currentUser;
  return user ? user.getIdToken() : null;
}

export { getFirebase };
