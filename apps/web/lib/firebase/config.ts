import { z } from "@/lib/zod";

/**
 * Firebase web config. Every value is public by design (it ships in the browser bundle);
 * secrets never go in NEXT_PUBLIC_* variables. Each variable is referenced literally so
 * Next.js can inline it at build time.
 */
const schema = z.object({
  apiKey: z.string().min(1),
  authDomain: z.string().min(1),
  projectId: z.string().min(1),
  storageBucket: z.string().min(1),
  messagingSenderId: z.string().min(1),
  appId: z.string().min(1),
  recaptchaSiteKey: z.string().min(1),
});

export type FirebaseWebConfig = z.infer<typeof schema>;

export function readFirebaseConfig(): FirebaseWebConfig {
  const parsed = schema.safeParse({
    apiKey: process.env.NEXT_PUBLIC_FIREBASE_API_KEY,
    authDomain: process.env.NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN,
    projectId: process.env.NEXT_PUBLIC_FIREBASE_PROJECT_ID,
    storageBucket: process.env.NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET,
    messagingSenderId: process.env.NEXT_PUBLIC_FIREBASE_MESSAGING_SENDER_ID,
    appId: process.env.NEXT_PUBLIC_FIREBASE_APP_ID,
    recaptchaSiteKey: process.env.NEXT_PUBLIC_RECAPTCHA_SITE_KEY,
  });
  if (!parsed.success) {
    const missing = parsed.error.issues.map((i) => i.path.join(".")).join(", ");
    throw new Error(
      `Firebase config is missing or invalid (${missing}). Copy apps/web/.env.example to .env.local, or set NEXT_PUBLIC_AUTH_MODE=mock for tests.`,
    );
  }
  return parsed.data;
}

/**
 * "mock" signs in a fake user without Firebase. Only for tests and previews that also run
 * on mock data: it is refused when the real API is in use (see assertAuthModeAllowed).
 */
export const AUTH_MODE: "firebase" | "mock" =
  process.env.NEXT_PUBLIC_AUTH_MODE === "mock" ? "mock" : "firebase";

export function assertAuthModeAllowed(mockingEnabled: boolean) {
  if (AUTH_MODE === "mock" && !mockingEnabled) {
    throw new Error("NEXT_PUBLIC_AUTH_MODE=mock is only allowed together with API mocking.");
  }
}
