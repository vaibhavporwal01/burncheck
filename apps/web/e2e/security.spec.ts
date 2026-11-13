import { expect, test } from "@playwright/test";

const ROUTES = [
  "/",
  "/signin",
  "/app",
  "/app/history",
  "/connect",
  "/app/findings/0b6e1d3a-0000-4000-8000-000000000003",
];

test.describe("Security headers and CSP", () => {
  test("pages send a nonce CSP and hardening headers", async ({ request }) => {
    const res = await request.get("/app");
    const h = res.headers();
    const csp = h["content-security-policy"] ?? "";
    expect(csp).toMatch(/script-src 'self' 'nonce-[A-Za-z0-9+/=]+' 'strict-dynamic'/);
    expect(csp).not.toMatch(/script-src[^;]*'unsafe-inline'/);
    expect(csp).toContain("frame-ancestors 'none'");
    expect(h["strict-transport-security"]).toContain("max-age=63072000");
    expect(h["x-content-type-options"]).toBe("nosniff");
    expect(h["x-frame-options"]).toBe("DENY");
    expect(h["x-powered-by"]).toBeUndefined();

    const again = (await request.get("/app")).headers()["content-security-policy"];
    expect(again).not.toBe(csp); // fresh nonce per request
  });

  for (const route of ROUTES) {
    test(`no CSP violations on ${route}`, async ({ page }) => {
      await page.addInitScript(() => {
        (window as unknown as { __cspViolations: string[] }).__cspViolations = [];
        document.addEventListener("securitypolicyviolation", (e) => {
          (window as unknown as { __cspViolations: string[] }).__cspViolations.push(
            `${e.violatedDirective} ${e.blockedURI}`,
          );
        });
      });
      await page.goto(route, { waitUntil: "networkidle" });
      await page.waitForTimeout(500);
      const violations = await page.evaluate(
        () => (window as unknown as { __cspViolations: string[] }).__cspViolations,
      );
      expect(violations).toEqual([]);
    });
  }
});
