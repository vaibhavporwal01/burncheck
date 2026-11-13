/**
 * Content Security Policy (ADR 0002). Scripts are strict: a fresh nonce per request plus
 * 'strict-dynamic', never 'unsafe-inline', so injected <script> tags can't run (SPEC
 * loophole 7). Styles allow 'unsafe-inline' because sonner and reCAPTCHA inject <style>
 * elements at runtime; a nonce would make browsers ignore 'unsafe-inline'.
 */
export interface CspOptions {
  nonce: string;
  isDev: boolean;
  /** Firebase auth domain (sign-in popup/redirect frame), e.g. burn-check.firebaseapp.com */
  authDomain?: string;
  /** Absolute API origin when the API is not same-origin. */
  apiOrigin?: string;
}

const GOOGLE_SCRIPT_HOSTS = [
  "https://apis.google.com",
  "https://www.google.com/recaptcha/",
  "https://www.gstatic.com/recaptcha/",
];

const FIREBASE_CONNECT = [
  "https://identitytoolkit.googleapis.com",
  "https://securetoken.googleapis.com",
  "https://firebaseinstallations.googleapis.com",
  "https://content-firebaseappcheck.googleapis.com",
  "https://recaptchaenterprise.googleapis.com",
  "https://www.google.com/recaptcha/",
];

export function buildCsp({ nonce, isDev, authDomain, apiOrigin }: CspOptions): string {
  const directives: Record<string, string[]> = {
    "default-src": ["'self'"],
    // 'strict-dynamic' lets the nonce'd Firebase SDK load reCAPTCHA and gapi; the host list
    // is only a fallback for browsers without CSP3.
    "script-src": [
      "'self'",
      `'nonce-${nonce}'`,
      "'strict-dynamic'",
      ...GOOGLE_SCRIPT_HOSTS,
      ...(isDev ? ["'unsafe-eval'"] : []),
    ],
    "style-src": ["'self'", "'unsafe-inline'"],
    "img-src": [
      "'self'",
      "data:",
      "blob:",
      "https://lh3.googleusercontent.com",
      "https://www.gstatic.com",
    ],
    "font-src": ["'self'", "data:"],
    "connect-src": [
      "'self'",
      ...FIREBASE_CONNECT,
      ...(apiOrigin ? [apiOrigin] : []),
      ...(isDev ? ["ws:"] : []),
    ],
    "frame-src": [
      ...(authDomain ? [`https://${authDomain}`] : []),
      "https://www.google.com/recaptcha/",
      "https://recaptcha.google.com/recaptcha/",
    ],
    "worker-src": ["'self'", "blob:"],
    "manifest-src": ["'self'"],
    "object-src": ["'none'"],
    "base-uri": ["'self'"],
    "form-action": ["'self'"],
    "frame-ancestors": ["'none'"],
  };
  return Object.entries(directives)
    .map(([k, v]) => `${k} ${v.join(" ")}`)
    .join("; ");
}

/** 128 random bits, base64. */
export function newNonce(): string {
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  return btoa(String.fromCharCode(...bytes));
}
