import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { parse } from "yaml";
import raw from "@/content/setup-guide.json";
import policy from "@/lib/generated/readonly-policy.json";
import { fill, setupGuide, setupGuideSchema } from "./setup-guide";
import { buildTrustPolicy } from "./trust-policy";

const template = parse(
  readFileSync(join(__dirname, "..", "..", "..", "templates", "burncheck-readonly.yaml"), "utf8"),
);

describe("setup guide content", () => {
  it("matches the schema: two tabs, six steps each, troubleshooting and remove access", () => {
    expect(() => setupGuideSchema.parse(raw)).not.toThrow();
    expect(setupGuide.tabs.map((t) => t.id)).toEqual(["cloudformation", "manual"]);
  });

  it("never hardcodes a permission count; {count} comes from the template", () => {
    const text = JSON.stringify(raw);
    expect(text).not.toMatch(/\b\d{2} read-only actions/);
    expect(fill("{count} read-only actions", { externalId: "x", roleName: "r" })).toBe(
      `${policy.count} read-only actions`,
    );
  });

  it("covers the SPEC troubleshooting cases on the CloudFormation tab", () => {
    const errors = setupGuide.tabs[0]!.troubleshooting.map((t) => t.error).join("\n");
    expect(errors).toContain("iam:CreateRole");
    expect(errors).toContain("ROLLBACK_COMPLETE");
    expect(errors).toMatch(/2 minutes/);
  });

  it("warns up front that Learner Lab and Educate accounts can't connect", () => {
    const no = setupGuide.beforeYouStart.filter((b) => !b.ok).map((b) => b.text);
    expect(no.join(" ")).toMatch(/Learner Lab.*Educate/);
  });

  it("the manual path never trusts a whole account", () => {
    const manual = JSON.stringify(setupGuide.tabs[1]);
    expect(manual).not.toMatch(/Another AWS account/);
    expect(manual).toContain("Custom trust policy");
  });
});

describe("buildTrustPolicy", () => {
  const arn = "arn:aws:iam::111122223333:role/burncheck-scanner";
  const ext = "bc_" + "a".repeat(40);

  it("is the template's trust policy with the parameters filled in", () => {
    const expected = JSON.parse(
      JSON.stringify(template.Resources.ReadOnlyRole.Properties.AssumeRolePolicyDocument)
        .replace('{"Ref":"BurnCheckScannerRoleArn"}', JSON.stringify(arn))
        .replace('{"Ref":"ExternalId"}', JSON.stringify(ext)),
    );
    expect(buildTrustPolicy(arn, ext)).toEqual(expected);
  });

  it("refuses an account root, a wildcard or a short ExternalId", () => {
    expect(() => buildTrustPolicy("arn:aws:iam::111122223333:root", ext)).toThrow();
    expect(() => buildTrustPolicy("*", ext)).toThrow();
    expect(() => buildTrustPolicy(arn, "short")).toThrow();
  });
});
