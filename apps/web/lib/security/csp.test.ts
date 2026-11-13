import { describe, expect, it } from "vitest";
import { buildCsp, newNonce } from "./csp";

const parse = (csp: string) =>
  Object.fromEntries(
    csp.split("; ").map((d) => {
      const [k, ...v] = d.split(" ");
      return [k!, v];
    }),
  );

describe("CSP (ADR 0002)", () => {
  const prod = parse(
    buildCsp({ nonce: "abc123", isDev: false, authDomain: "burn-check.firebaseapp.com" }),
  );

  it("allows scripts only by nonce + strict-dynamic, never unsafe-inline or eval in prod", () => {
    expect(prod["script-src"]).toContain("'nonce-abc123'");
    expect(prod["script-src"]).toContain("'strict-dynamic'");
    expect(prod["script-src"]).not.toContain("'unsafe-inline'");
    expect(prod["script-src"]).not.toContain("'unsafe-eval'");
  });

  it("blocks framing, plugins and base-tag hijacks", () => {
    expect(prod["frame-ancestors"]).toEqual(["'none'"]);
    expect(prod["object-src"]).toEqual(["'none'"]);
    expect(prod["base-uri"]).toEqual(["'self'"]);
    expect(prod["form-action"]).toEqual(["'self'"]);
  });

  it("allows the Firebase sign-in frame and App Check endpoints, nothing broader", () => {
    expect(prod["frame-src"]).toContain("https://burn-check.firebaseapp.com");
    expect(prod["connect-src"]).toContain("https://content-firebaseappcheck.googleapis.com");
    expect(prod["connect-src"]).not.toContain("*");
    expect(prod["default-src"]).toEqual(["'self'"]);
  });

  it("only allows eval and websockets in development", () => {
    const dev = parse(buildCsp({ nonce: "n", isDev: true }));
    expect(dev["script-src"]).toContain("'unsafe-eval'");
    expect(dev["connect-src"]).toContain("ws:");
    expect(prod["connect-src"]).not.toContain("ws:");
  });

  it("makes a fresh, unguessable nonce each time", () => {
    const a = newNonce();
    expect(a).not.toBe(newNonce());
    expect(atob(a)).toHaveLength(16);
  });
});
