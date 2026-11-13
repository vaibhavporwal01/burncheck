import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { FINDINGS, SCAN_REGIONS } from "@/lib/mocks/fixtures";
import { FLAKY_REGIONS, mockScanProgress } from "./mock-progress";
import { scanTiming, type ScanEvent } from "./progress";
import { initialScanState, scanReducer } from "./use-scan-progress";

describe("scanReducer", () => {
  it("tracks failed regions as troubled until they finish", () => {
    let s = initialScanState(["a", "b"]);
    const ev = (region: string, state: "failed" | "retrying" | "done"): ScanEvent => ({
      type: "region",
      region,
      state,
      checksDone: 0,
      checksTotal: 14,
      findingsCount: 0,
      monthlyCents: 0,
    });
    s = scanReducer(s, ev("a", "failed"));
    s = scanReducer(s, ev("b", "failed"));
    expect(s.troubled).toEqual(["a", "b"]);
    s = scanReducer(s, ev("a", "retrying"));
    expect(s.troubled).toEqual(["a", "b"]);
    s = scanReducer(s, ev("a", "done"));
    expect(s.troubled).toEqual(["b"]);
    expect(s.regions.find((r) => r.region === "a")?.state).toBe("done");
  });

  it("ignores a finding it has already seen", () => {
    const f = { id: "x" } as never;
    const s = scanReducer(scanReducer(initialScanState(), { type: "finding", finding: f }), {
      type: "finding",
      finding: f,
    });
    expect(s.findings).toHaveLength(1);
  });
});

describe("mock scan progress source", () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it("emits every region, fails two once then retries them, and completes with all open findings", () => {
    const events: ScanEvent[] = [];
    const stop = mockScanProgress.subscribe("scan", (e) => events.push(e));
    vi.advanceTimersByTime(scanTiming.tickMs * 500);
    stop();

    const s = events.reduce(scanReducer, initialScanState());
    expect(s.complete).toBe(true);
    expect(s.troubled).toEqual([]);
    expect(s.regions.every((r) => r.state === "done")).toBe(true);
    expect(s.regions.map((r) => r.region)).toEqual(SCAN_REGIONS);

    const failed = events.filter((e) => e.type === "region" && e.state === "failed");
    expect(failed.map((e) => (e.type === "region" ? e.region : ""))).toEqual([...FLAKY_REGIONS]);

    const open = FINDINGS.filter((f) => f.status === "open").map((f) => f.id);
    expect(s.findings.map((f) => f.id).sort()).toEqual([...open].sort());
    // Region totals are integer cents summed from the findings in that region.
    const east = s.regions.find((r) => r.region === "us-east-1")!;
    const expected = FINDINGS.filter((f) => f.status === "open" && f.region === "us-east-1").reduce(
      (n, f) => n + f.estimatedMonthlyCents,
      0,
    );
    expect(east.monthlyCents).toBe(expected);
  });

  it("stops emitting after unsubscribe", () => {
    const events: ScanEvent[] = [];
    const stop = mockScanProgress.subscribe("scan", (e) => events.push(e));
    vi.advanceTimersByTime(scanTiming.tickMs * 2);
    stop();
    const n = events.length;
    vi.advanceTimersByTime(scanTiming.tickMs * 500);
    expect(events).toHaveLength(n);
  });
});
