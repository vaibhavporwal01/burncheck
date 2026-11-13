"use client";

import { useEffect, useReducer } from "react";
import type { Schemas } from "@/lib/api/client";
import { SCAN_REGIONS } from "@/lib/mocks/fixtures";
import type { RegionState, ScanEvent } from "./progress";

export interface RegionProgress {
  region: string;
  state: RegionState;
  checksDone: number;
  checksTotal: number;
  findingsCount: number;
  monthlyCents: number;
}

export interface ScanProgressState {
  regions: RegionProgress[];
  global: Record<"security" | "billing", { done: number; total: number }>;
  findings: Schemas["FindingSummary"][];
  complete: boolean;
  /** Regions that failed and are being retried (partial-scan banner). */
  troubled: string[];
}

export function initialScanState(regions: string[] = SCAN_REGIONS): ScanProgressState {
  return {
    regions: regions.map((region) => ({
      region,
      state: "queued",
      checksDone: 0,
      checksTotal: 14,
      findingsCount: 0,
      monthlyCents: 0,
    })),
    global: { security: { done: 0, total: 8 }, billing: { done: 0, total: 3 } },
    findings: [],
    complete: false,
    troubled: [],
  };
}

export function scanReducer(s: ScanProgressState, e: ScanEvent): ScanProgressState {
  switch (e.type) {
    case "global":
      return {
        ...s,
        global: { ...s.global, [e.category]: { done: e.checksDone, total: e.checksTotal } },
      };
    case "region": {
      const troubled =
        e.state === "failed" || e.state === "retrying"
          ? [...new Set([...s.troubled, e.region])]
          : e.state === "done"
            ? s.troubled.filter((r) => r !== e.region)
            : s.troubled;
      return {
        ...s,
        troubled,
        regions: s.regions.map((r) =>
          r.region === e.region
            ? {
                region: r.region,
                state: e.state,
                checksDone: e.checksDone,
                checksTotal: e.checksTotal,
                findingsCount: e.findingsCount,
                monthlyCents: e.monthlyCents,
              }
            : r,
        ),
      };
    }
    case "finding":
      return s.findings.some((f) => f.id === e.finding.id)
        ? s
        : { ...s, findings: [...s.findings, e.finding] };
    case "complete":
      return { ...s, complete: true, troubled: e.failedRegions };
  }
}

/** Subscribe to live progress for a scan (mock source until the WebSocket exists). */
export function useScanProgress(scanId: string | null): ScanProgressState {
  const [state, dispatch] = useReducer(scanReducer, undefined, () => initialScanState());
  useEffect(() => {
    if (!scanId) return;
    let unsubscribe = () => {};
    let cancelled = false;
    void import("./mock-progress").then(({ mockScanProgress }) => {
      if (!cancelled) unsubscribe = mockScanProgress.subscribe(scanId, dispatch);
    });
    return () => {
      cancelled = true;
      unsubscribe();
    };
  }, [scanId]);
  return state;
}
