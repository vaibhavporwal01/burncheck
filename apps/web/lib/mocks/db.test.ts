import { describe, expect, it } from "vitest";
import { buildReport, db, recheck } from "./db";
import { FINDINGS, RESOURCES } from "./fixtures";

describe("mock fixtures", () => {
  it("has 14 findings across all severities and ~40 resources in 3 regions", () => {
    expect(FINDINGS).toHaveLength(14);
    expect(new Set(FINDINGS.map((f) => f.severity))).toEqual(
      new Set(["critical", "high", "medium", "low"]),
    );
    expect(RESOURCES.length).toBeGreaterThanOrEqual(38);
    expect(new Set(RESOURCES.map((r) => r.region).filter(Boolean))).toEqual(
      new Set(["us-east-1", "ap-south-1", "eu-west-1"]),
    );
  });

  it("keeps totals consistent in integer cents", () => {
    const report = buildReport();
    const serviceSum = report.burnByService!.reduce((t, s) => t + s.monthlyCents, 0);
    expect(report.burnMonthlyCents).toBe(14837);
    expect(serviceSum).toBe(report.burnMonthlyCents);
    expect(report.score).toBe(41);
    expect(report.findingsBySeverity).toEqual({
      critical: 1,
      high: 4,
      medium: 4,
      low: 1,
      fixed: 3,
    });
  });

  it("re-check is the only path to Fixed and lowers the burn", () => {
    const nat = db.findings.find((f) => f.checkId === "burner.nat_gateway")!;
    const res = recheck(nat);
    expect(res).toMatchObject({ outcome: "fixed", savedMonthlyCents: 3285 });
    expect(buildReport().burnMonthlyCents).toBe(14837 - 3285);

    const root = db.findings.find((f) => f.checkId === "security.root_mfa")!;
    expect(recheck(root).outcome).toBe("still_present");
    expect(root.status).toBe("open");
  });
});
