import type { Schemas } from "@/lib/api/client";
import { costRange, sumRanges } from "@/lib/cost";
import { rangeField, totalOf } from "./ranges";
import {
  FINDINGS,
  fxRate,
  LINK_ID,
  LINKS,
  me,
  PROJECTS,
  REPORT_ID,
  RESOURCES,
  runway,
  SCAN_ID,
  SCAN_REGIONS,
  SCANNED_AT,
} from "./fixtures";
import { INCIDENTS, SEED_WRONG_REPORTS, SETTINGS } from "./fixtures-extra";

type Finding = Schemas["Finding"];
type Resource = Schemas["Resource"];

/**
 * In-memory, mutable copy of the fixtures. Re-check and snooze change it, so the UI
 * behaves like the real API within one session. `resetDb()` restores the fixtures
 * (used between tests).
 */
interface Db {
  findings: Finding[];
  resources: Resource[];
  wrongReports: Schemas["WrongFindingReport"][];
  conversations: Map<string, Schemas["ChatMessage"][]>;
  scans: Schemas["Scan"][];
  previews: Map<string, Schemas["TutorialPreview"]>;
  plans: Schemas["Plan"][];
  teardowns: Map<string, Schemas["Teardown"]>;
  incidents: Schemas["Incident"][];
  settings: Schemas["Settings"];
  chatCount: number;
  links: Schemas["Link"][];
  deleted: boolean;
  /** Connect AWS mock: when each pending link was created (ms). */
  linkCreatedAt: Map<string, number>;
  /** Pending links connect by themselves after this long (the "stack finished" moment). */
  connectDelayMs: number;
  /** Timestamps of manual verify attempts (5 per hour, SPEC loophole 16). */
  verifyAttempts: number[];
}

const clone = <T>(v: T): T => structuredClone(v);

function fresh(): Db {
  return {
    findings: clone(FINDINGS),
    resources: clone(RESOURCES),
    wrongReports: clone(SEED_WRONG_REPORTS),
    conversations: new Map(),
    scans: [],
    previews: new Map(),
    plans: [],
    teardowns: new Map(),
    incidents: clone(INCIDENTS),
    settings: clone(SETTINGS),
    chatCount: 2,
    links: clone(LINKS),
    deleted: false,
    linkCreatedAt: new Map(),
    connectDelayMs: 8000,
    verifyAttempts: [],
  };
}

export let db: Db = fresh();
export function resetDb() {
  db = fresh();
}

export { fxRate, LINK_ID, me, PROJECTS, runway };

/** Score is always out of 100 (DECISIONS #9): 100 minus weighted open findings. */
const WEIGHT: Record<Schemas["Severity"], number> = { critical: 13, high: 7, medium: 4, low: 2 };

export function summary(f: Finding): Schemas["FindingSummary"] {
  return {
    id: f.id,
    linkId: f.linkId,
    checkId: f.checkId,
    title: f.title,
    category: f.category,
    severity: f.severity,
    status: f.status,
    region: f.region,
    resource: f.resource,
    estimatedMonthlyCents: f.estimatedMonthlyCents,
    ...(f.estimatedMonthlyRange ? { estimatedMonthlyRange: f.estimatedMonthlyRange } : {}),
    firstSeenAt: f.firstSeenAt,
  };
}

const SEV_RANK: Record<Schemas["Severity"], number> = { critical: 0, high: 1, medium: 2, low: 3 };

/** Home ordering: $/month first, then severity (SPEC "Fix loop"). */
export function byCostThenSeverity(a: Finding, b: Finding) {
  return (
    b.estimatedMonthlyCents - a.estimatedMonthlyCents || SEV_RANK[a.severity] - SEV_RANK[b.severity]
  );
}

export function bySeverityThenCost(a: Finding, b: Finding) {
  return (
    SEV_RANK[a.severity] - SEV_RANK[b.severity] || b.estimatedMonthlyCents - a.estimatedMonthlyCents
  );
}

export function buildReport(): Schemas["Report"] {
  const open = db.findings.filter((f) => f.status === "open");
  const counts = { critical: 0, high: 0, medium: 0, low: 0, fixed: 0 };
  for (const f of db.findings) {
    if (f.status === "open") counts[f.severity] += 1;
    if (f.status === "fixed") counts.fixed += 1;
  }
  const penalty = open.reduce((t, f) => t + WEIGHT[f.severity], 0);

  const byService = new Map<string, Schemas["CentsRange"]>();
  for (const r of db.resources) {
    if (r.estimatedMonthlyCents > 0) {
      const soFar = byService.get(r.service) ?? { minCents: 0, maxCents: 0 };
      byService.set(r.service, sumRanges([soFar, costRange(r)]));
    }
  }

  // "Fix first": critical first (it is urgent even at $0), then cost and severity.
  const fixFirst = [...open]
    .sort((a, b) =>
      a.severity === "critical" && b.severity !== "critical"
        ? -1
        : b.severity === "critical" && a.severity !== "critical"
          ? 1
          : byCostThenSeverity(a, b),
    )
    .slice(0, 3)
    .map(summary);

  return {
    id: REPORT_ID,
    linkId: LINK_ID,
    scanId: SCAN_ID,
    status: "complete",
    scannedAt: SCANNED_AT,
    score: Math.max(0, 100 - penalty),
    burnMonthlyCents: totalOf(db.resources).minCents,
    ...rangeField("burnMonthlyRange", totalOf(db.resources)),
    regionsScanned: SCAN_REGIONS.length,
    findingsBySeverity: counts,
    fixFirst,
    burnByService: [...byService.entries()]
      .map(([service, range]) => ({
        service,
        monthlyCents: range.minCents,
        ...rangeField("monthlyRange", range),
      }))
      .sort((a, b) => b.monthlyCents - a.monthlyCents),
    coverageGaps: [],
    // The notes a Free plan account gets (CheckRegistry.NOT_CHECKED in services/common).
    notChecked: [
      {
        id: "s3-acl-not-checked",
        checkId: "s3-public",
        text: "Public access granted only through bucket ACLs is not checked (that needs s3:GetBucketAcl). New buckets have ACLs off by default.",
      },
      {
        id: "elasticache-serverless-not-checked",
        checkId: "elasticache-cluster",
        text: "ElastiCache Serverless caches are not listed; only node-based clusters are.",
      },
      {
        id: "eks-opensearch-count-only",
        checkId: "eks-cluster",
        text: "EKS clusters and OpenSearch domains are found and counted, but not inspected (size, node count).",
      },
    ],
  };
}

/** Mock re-check: burners pass (the user deleted the resource); others still fail. */
export function recheck(f: Finding): Schemas["RecheckResult"] {
  if (f.status === "fixed") return { outcome: "fixed", finding: f, savedMonthlyCents: 0 };
  if (f.category !== "burner")
    return { outcome: "still_present", finding: f, savedMonthlyCents: 0 };

  f.status = "fixed";
  f.fixedAt = new Date().toISOString();
  f.snooze = null;
  const resourceId = f.resource?.resourceId;
  if (resourceId) db.resources = db.resources.filter((r) => r.id !== resourceId);
  return {
    outcome: "fixed",
    finding: f,
    savedMonthlyCents: f.estimatedMonthlyCents,
    ...rangeField("savedMonthlyRange", costRange(f)),
  };
}
