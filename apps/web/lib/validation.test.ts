import { describe, expect, it } from "vitest";
import { safeConsoleUrl, snoozeSchema, wrongReportSchema } from "./validation";

describe("snoozeSchema", () => {
  it("trims and requires a reason", () => {
    expect(snoozeSchema.safeParse({ reason: "  " }).success).toBe(false);
    expect(snoozeSchema.parse({ reason: " my server " })).toEqual({ reason: "my server" });
  });
  it("caps the reason at 200 characters and rejects unknown fields", () => {
    expect(snoozeSchema.safeParse({ reason: "x".repeat(201) }).success).toBe(false);
    expect(snoozeSchema.safeParse({ reason: "ok", extra: 1 }).success).toBe(false);
  });
});

describe("wrongReportSchema", () => {
  it("drops an empty note and defaults to no resource name", () => {
    expect(wrongReportSchema.parse({ note: "  ", includeResourceName: false })).toEqual({
      includeResourceName: false,
    });
  });
});

describe("safeConsoleUrl", () => {
  it.each([
    ["https://us-east-1.console.aws.amazon.com/ec2/home", true],
    ["https://console.aws.amazon.com/iam/home", true],
    ["javascript:alert(1)", false],
    ["http://console.aws.amazon.com/", false],
    ["https://console.aws.amazon.com.evil.example/", false],
    [null, false],
  ])("%s -> %s", (url, ok) => {
    expect(safeConsoleUrl(url) !== null).toBe(ok);
  });
});
