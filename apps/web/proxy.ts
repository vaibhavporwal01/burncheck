import { NextResponse, type NextRequest } from "next/server";
import { buildCsp, newNonce } from "@/lib/security/csp";

/** Sets a per-request nonce CSP (ADR 0002). Next.js reads the nonce from the request header. */
export function proxy(request: NextRequest) {
  const nonce = newNonce();
  const apiBase = process.env.NEXT_PUBLIC_API_BASE_URL;
  const csp = buildCsp({
    nonce,
    isDev: process.env.NODE_ENV === "development",
    authDomain: process.env.NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN,
    apiOrigin: apiBase && /^https?:\/\//.test(apiBase) ? new URL(apiBase).origin : undefined,
  });

  const requestHeaders = new Headers(request.headers);
  requestHeaders.set("x-nonce", nonce);
  requestHeaders.set("Content-Security-Policy", csp);

  const response = NextResponse.next({ request: { headers: requestHeaders } });
  response.headers.set("Content-Security-Policy", csp);
  return response;
}

export const config = {
  matcher: [
    {
      // Pages only: skip Next's static assets, the MSW worker and files with an extension.
      source: "/((?!_next/static|_next/image|mockServiceWorker\\.js|.*\\.[a-z0-9]+$).*)",
      missing: [
        { type: "header", key: "next-router-prefetch" },
        { type: "header", key: "purpose", value: "prefetch" },
      ],
    },
  ],
};
