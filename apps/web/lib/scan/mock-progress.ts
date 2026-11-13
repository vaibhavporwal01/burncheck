import { summary } from "@/lib/mocks/db";
import { FINDINGS, SCAN_REGIONS } from "@/lib/mocks/fixtures";
import {
  BILLING_CHECKS,
  CHECKS_PER_REGION,
  scanTiming,
  SECURITY_CHECKS,
  type ScanEvent,
  type ScanProgressSource,
} from "./progress";

/** Regions that fail once (throttled) and succeed on retry, to show the partial-scan banner. */
export const FLAKY_REGIONS: readonly string[] = ["eu-north-1", "sa-east-1"];
const CONCURRENCY = 3;

/**
 * Replays the fixture account: global checks first, then regions three at a time, each
 * region's open findings as it finishes. Deterministic order, timer-driven.
 */
export const mockScanProgress: ScanProgressSource = {
  subscribe(_scanId, onEvent) {
    const timers: ReturnType<typeof setTimeout>[] = [];
    let t = 0;
    const at = (ticks: number, e: ScanEvent) => {
      t += ticks;
      const when = t;
      timers.push(setTimeout(() => onEvent(e), when * scanTiming.tickMs));
    };

    const open = FINDINGS.filter((f) => f.status === "open");
    const global = open.filter((f) => f.region === null);

    // Global (account-wide) checks.
    at(1, { type: "global", category: "security", checksDone: 4, checksTotal: SECURITY_CHECKS });
    at(1, {
      type: "global",
      category: "security",
      checksDone: SECURITY_CHECKS,
      checksTotal: SECURITY_CHECKS,
    });
    for (const f of global) at(0, { type: "finding", finding: summary(f) });
    at(1, {
      type: "global",
      category: "billing",
      checksDone: BILLING_CHECKS,
      checksTotal: BILLING_CHECKS,
    });

    // Regions, CONCURRENCY at a time.
    const regions = [...SCAN_REGIONS];
    const failedOnce = new Set<string>();
    for (let i = 0; i < regions.length; i += CONCURRENCY) {
      const batch = regions.slice(i, i + CONCURRENCY);
      for (const region of batch) {
        at(0, {
          type: "region",
          region,
          state: "running",
          checksDone: 0,
          checksTotal: CHECKS_PER_REGION,
          findingsCount: 0,
          monthlyCents: 0,
        });
      }
      for (const step of [5, 10]) {
        at(1, {
          type: "region",
          region: batch[0]!,
          state: "running",
          checksDone: step,
          checksTotal: CHECKS_PER_REGION,
          findingsCount: 0,
          monthlyCents: 0,
        });
        for (const region of batch.slice(1)) {
          at(0, {
            type: "region",
            region,
            state: "running",
            checksDone: step - 2,
            checksTotal: CHECKS_PER_REGION,
            findingsCount: 0,
            monthlyCents: 0,
          });
        }
      }
      for (const region of batch) {
        if (FLAKY_REGIONS.includes(region) && !failedOnce.has(region)) {
          failedOnce.add(region);
          at(1, {
            type: "region",
            region,
            state: "failed",
            checksDone: 6,
            checksTotal: CHECKS_PER_REGION,
            findingsCount: 0,
            monthlyCents: 0,
          });
          continue;
        }
        const found = open.filter((f) => f.region === region);
        for (const f of found) at(0, { type: "finding", finding: summary(f) });
        at(1, {
          type: "region",
          region,
          state: "done",
          checksDone: CHECKS_PER_REGION,
          checksTotal: CHECKS_PER_REGION,
          findingsCount: found.length,
          monthlyCents: found.reduce((s, f) => s + f.estimatedMonthlyCents, 0),
        });
      }
    }

    // Retry the failed regions together.
    const retry = [...failedOnce];
    for (const [i, region] of retry.entries()) {
      at(i === 0 ? 1 : 0, {
        type: "region",
        region,
        state: "retrying",
        checksDone: 0,
        checksTotal: CHECKS_PER_REGION,
        findingsCount: 0,
        monthlyCents: 0,
      });
    }
    for (const [i, region] of retry.entries()) {
      at(i === 0 ? 2 : 0, {
        type: "region",
        region,
        state: "done",
        checksDone: CHECKS_PER_REGION,
        checksTotal: CHECKS_PER_REGION,
        findingsCount: 0,
        monthlyCents: 0,
      });
    }
    at(1, { type: "complete", status: "complete", failedRegions: [] });

    return () => timers.forEach(clearTimeout);
  },
};
