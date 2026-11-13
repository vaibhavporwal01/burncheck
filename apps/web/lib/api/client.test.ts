import { describe, expect, expectTypeOf, it } from "vitest";
import { newIdempotencyKey, type Schemas } from "./client";

describe("api client", () => {
  it("generates a v4 UUID idempotency key per call", () => {
    const a = newIdempotencyKey();
    expect(a).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
    expect(newIdempotencyKey()).not.toBe(a);
  });

  it("types money as integer cents and has no mark-fixed status", () => {
    expectTypeOf<Schemas["Report"]["burnMonthlyCents"]>().toEqualTypeOf<number>();
    expectTypeOf<Schemas["FindingStatus"]>().toEqualTypeOf<"open" | "snoozed" | "fixed">();
    expectTypeOf<Schemas["ChatContext"]>().toHaveProperty("page");
  });
});
