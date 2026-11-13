import { createHash } from "node:crypto";
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { parse } from "yaml";
import permissions from "@/content/permissions.json";
import generated from "@/lib/generated/readonly-policy.json";

/**
 * Allowlist test (CLAUDE.md security rule 1): the student role template, SPEC's
 * "Security baseline" list and the generated web copy must match exactly, in both
 * directions. If this fails, a permission was added or removed in one place only.
 */
const ROOT = join(__dirname, "..", "..", "..");
const templateRaw = readFileSync(join(ROOT, "templates", "burncheck-readonly.yaml"));
const template = parse(templateRaw.toString("utf8"));
const statement =
  template.Resources.ReadOnlyRole.Properties.Policies[0].PolicyDocument.Statement[0];
const templateActions: string[] = statement.Action;

function specActions(): string[] {
  const spec = readFileSync(join(ROOT, "docs", "SPEC.md"), "utf8");
  const line = spec.split("\n").find((l) => l.startsWith("Read-only policy actions ("));
  if (!line) throw new Error("SPEC 'Read-only policy actions' line not found");
  const declared = Number(line.match(/\((\d+);/)?.[1]);
  const actions = [...line.matchAll(/`([a-z0-9-]+:[A-Za-z]+)`/g)].map((m) => m[1]!);
  expect(actions.length, "SPEC declares a count that matches its own list").toBe(declared);
  return actions;
}

const sorted = (a: string[]) => [...a].sort();

describe("student read-only role template", () => {
  it("grants exactly the SPEC allowlist (no extra, none missing)", () => {
    const spec = specActions();
    expect(sorted(templateActions)).toEqual(sorted(spec));
    expect(new Set(templateActions).size).toBe(templateActions.length);
  });

  it("has no wildcards and only read-style actions", () => {
    for (const a of templateActions) {
      expect(a, a).not.toContain("*");
      expect(a, a).toMatch(/^[a-z0-9-]+:(List|Describe|Get|View)[A-Za-z]*$/);
    }
  });

  it("is one Allow statement, trusts only the scanner role and requires the ExternalId", () => {
    const role = template.Resources.ReadOnlyRole.Properties;
    expect(role.Policies).toHaveLength(1);
    expect(statement.Effect).toBe("Allow");
    const trust = role.AssumeRolePolicyDocument.Statement;
    expect(trust).toHaveLength(1);
    expect(trust[0].Principal).toEqual({ AWS: { Ref: "BurnCheckScannerRoleArn" } });
    expect(trust[0].Condition).toEqual({
      StringEquals: { "sts:ExternalId": { Ref: "ExternalId" } },
    });
    expect(role.RoleName).toEqual({ "Fn::Sub": "BurnCheckReadOnly-${LinkSuffix}" });
    expect(template.Parameters.ExternalId.MinLength).toBeGreaterThanOrEqual(32);
    expect(Object.keys(template.Resources)).toEqual(["ReadOnlyRole"]);
  });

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
