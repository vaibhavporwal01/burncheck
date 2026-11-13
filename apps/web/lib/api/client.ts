import createClient from "openapi-fetch";
import { getAppCheckToken, getIdToken } from "@/lib/auth/store";
import type { components, paths } from "./schema";

export type Schemas = components["schemas"];

/** Base URL of the BurnCheck API. MSW intercepts it in development, previews and tests. */
export const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL ?? "/v1";

function resolveBase(): string {
  // openapi-fetch builds `new Request(url)`, which needs an absolute URL outside a page.
  if (/^https?:\/\//.test(API_BASE_URL) || typeof window === "undefined") return API_BASE_URL;
  return new URL(API_BASE_URL, window.location.origin).toString().replace(/\/$/, "");
}

/** Typed client generated from api/openapi.yaml. */
export const api = createClient<paths>({
  baseUrl: resolveBase(),
  // Look fetch up per call, so anything that patches it later (MSW in tests) is used.
  fetch: (request) => globalThis.fetch(request),
});

/**
 * Every request carries the Firebase ID token and an App Check token (CLAUDE.md rule 9).
 * The server verifies both from prompt 11; App Check enforcement is off until then.
 */
api.use({
  async onRequest({ request }) {
    const [idToken, appCheck] = await Promise.all([getIdToken(), getAppCheckToken()]);
    if (idToken) request.headers.set("Authorization", `Bearer ${idToken}`);
    if (appCheck) request.headers.set("X-Firebase-AppCheck", appCheck);
    return request;
  },
});

/** UUID per user click, sent as the Idempotency-Key header. */
export function newIdempotencyKey(): string {
  return crypto.randomUUID();
}

/** An RFC 9457 problem from the API, thrown by the query hooks. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly problem: Partial<Schemas["Problem"]>,
  ) {
    super(problem.title ?? `Request failed (${status})`);
    this.name = "ApiError";
  }
  get code() {
    return this.problem.code;
  }
}

/** Unwrap an openapi-fetch result: return data or throw ApiError. */
export async function unwrap<T>(
  p: Promise<{ data?: T; error?: unknown; response: Response }>,
): Promise<T> {
  const { data, error, response } = await p;
  if (error !== undefined || !response.ok) {
    const problem = (error && typeof error === "object" ? error : {}) as Partial<
      Schemas["Problem"]
    >;
    throw new ApiError(response.status, problem);
  }
  return data as T;
}
