import { createHash } from "node:crypto";
import { readdirSync, readFileSync, statSync } from "node:fs";
import { join, relative } from "node:path";
import { describe, expect, it } from "vitest";

const WEB = join(__dirname, "..");
const BRAND = join(WEB, "..", "..", "brand");

function walk(dir: string): string[] {
  return readdirSync(dir).flatMap((name) => {
    const p = join(dir, name);
    return statSync(p).isDirectory() ? walk(p) : [p];
  });
}

describe("design rules", () => {
  it("has no raw hex colors in components or pages (CLAUDE.md design rules)", () => {
    // manifest.ts is exempt: web manifests need literal colors.
    const files = [...walk(join(WEB, "components")), ...walk(join(WEB, "app"))].filter(
      (f) => /\.(tsx?|css)$/.test(f) && !f.endsWith("globals.css") && !f.endsWith("manifest.ts"),
    );
    const offenders = files.flatMap((f) =>
      readFileSync(f, "utf8")
        .split("\n")
        .map((line, i) => ({ line, i }))
        .filter(({ line }) => /#[0-9a-fA-F]{3,8}\b/.test(line) && !/["'`]#["'`]/.test(line))
        .map(({ i }) => `${relative(WEB, f)}:${i + 1}`),
    );
    expect(offenders).toEqual([]);
  });

  it("serves brand assets byte-identical to brand/ (the source of truth)", () => {
    const files = [
      "favicon.ico",
      "favicon.svg",
      "apple-touch-icon.png",
      "icon-192.png",
      "icon-512.png",
      "mark.svg",
      "logo-dark.svg",
      "logo-light.svg",
    ];
    const sha = (p: string) => createHash("sha256").update(readFileSync(p)).digest("hex");
    for (const f of files) {
      expect(sha(join(WEB, "public", f)), f).toBe(sha(join(BRAND, f)));
    }
  });
});
