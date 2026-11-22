import { createHash } from "node:crypto";
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { parse } from "yaml";
import permissions from "@/content/permissions.json";
import generated from "@/lib/generated/readonly-policy.json";

/**
 * Keeps the web copy in step with the student role template: the generated policy JSON (count,
 * SHA-256, "Copy policy JSON") and the plain-English explanations.
 *
 * The allowlist test itself (template = SPEC "Security baseline", no wildcards, trust policy)
 * lives in services/common: ReadOnlyRoleTemplateTest.
 */
const ROOT = join(__dirname, "..", "..", "..");
const templateRaw = readFileSync(join(ROOT, "templates", "burncheck-readonly.yaml"));
const template = parse(templateRaw.toString("utf8"));
const statement =
  template.Resources.ReadOnlyRole.Properties.Policies[0].PolicyDocument.Statement[0];
const templateActions: string[] = statement.Action;

const sorted = (a: string[]) => [...a].sort();

describe("student read-only role template: web copy", () => {
  it("matches the generated web copy (run pnpm gen:policy if this fails)", () => {
    expect(generated.sha256).toBe(createHash("sha256").update(templateRaw).digest("hex"));
    expect(generated.actions).toEqual(sorted(templateActions));
    expect(generated.count).toBe(templateActions.length);
    expect(generated.policyDocument).toEqual(
      template.Resources.ReadOnlyRole.Properties.Policies[0].PolicyDocument,
    );
  });

  it("explains every granted action in plain English, and nothing extra", () => {
    const explained = permissions.groups.flatMap((g) => Object.keys(g.actions));
    expect(sorted(explained)).toEqual(sorted(templateActions));
  });
});
