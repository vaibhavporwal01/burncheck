import type { Schemas } from "@/lib/api/client";

/**
 * Live scan progress. In v1 it arrives over the WebSocket API (prompt 14); until then a
 * mock source replays fixture results with realistic timing. The UI only sees this interface.
 */
export type RegionState = "queued" | "running" | "done" | "failed" | "retrying";

export type ScanEvent =
  | { type: "global"; category: "security" | "billing"; checksDone: number; checksTotal: number }
  | {
      type: "region";
      region: string;
      state: RegionState;
      checksDone: number;
      checksTotal: number;
      findingsCount: number;
      monthlyCents: number;
    }
  | { type: "finding"; finding: Schemas["FindingSummary"] }
  | { type: "complete"; status: "complete" | "partial"; failedRegions: string[] };

export interface ScanProgressSource {
  subscribe(scanId: string, onEvent: (e: ScanEvent) => void): () => void;
}

/** Mock timing; tests shrink it. */
export const scanTiming = { tickMs: 320 };

export const CHECKS_PER_REGION = 14;
export const SECURITY_CHECKS = 8;
export const BILLING_CHECKS = 3;
