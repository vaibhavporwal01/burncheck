import createClient from "openapi-fetch";
import type { components, paths } from "./schema";

export type Schemas = components["schemas"];

/** Base URL of the BurnCheck API. MSW intercepts this in development and tests. */
export const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL ?? "/v1";

/** Typed client generated from api/openapi.yaml. */
export const api = createClient<paths>({ baseUrl: API_BASE_URL });

/** UUID per user click, sent as the Idempotency-Key header. */
export function newIdempotencyKey(): string {
  return crypto.randomUUID();
}
