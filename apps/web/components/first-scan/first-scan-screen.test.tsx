// Must load before modules that import next/navigation (vi.mock is hoisted).
import { navigationMock } from "@/test/navigation";
import { act, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { db, summary } from "@/lib/mocks/db";
import { FINDINGS, LINK_ID, SCAN_REGIONS } from "@/lib/mocks/fixtures";
import type { RegionState, ScanEvent } from "@/lib/scan/progress";
import { renderWithProviders } from "@/test/render";
import { FirstScanScreen } from "./first-scan-screen";

vi.mock("next/navigation", () => navigationMock());

// The test drives scan progress itself, one event at a time.
//
// It used to run the timer-driven mock source on real timers and wait for the "2 regions couldn't
// be scanned" banner. That banner exists only between two timer ticks. On a busy machine the
// overdue timers fire back to back, React renders once for all of them, and the banner state is
// never drawn, so the test failed (and under lighter load it hit the 5 s test timeout instead).
// The mock source's own sequence and timing are covered in lib/scan/progress.test.ts.
const source = vi.hoisted(() => ({ emit: null as ((e: ScanEvent) => void) | null }));
vi.mock("@/lib/scan/mock-progress", () => ({
  mockScanProgress: {
    subscribe(_scanId: string, onEvent: (e: ScanEvent) => void) {
      source.emit = onEvent;
      return () => {
        source.emit = null;
      };
    },
  },
}));

const SCAN_ID = "9a1b2c3d-0000-4000-8000-000000000001";
const FLAKY = ["eu-north-1", "sa-east-1"] as const;

function emit(...events: ScanEvent[]) {
  act(() => {
    for (const e of events) source.emit?.(e);
  });
}

function region(name: string, state: RegionState): ScanEvent {
  const done = state === "done";
  return {
    type: "region",
    region: name,
    state,
    checksDone: done ? 14 : 6,
    checksTotal: 14,
    findingsCount: 0,
    monthlyCents: 0,
  };
}

const banner = () => screen.queryByText(/couldn.t be scanned; retrying/);

beforeEach(() => {
  source.emit = null;
  db.scans.push({
    id: SCAN_ID,
    linkId: LINK_ID,
    status: "queued",
    trigger: "first_run",
    queuedAt: new Date().toISOString(),
    startedAt: null,
    finishedAt: null,
    regions: [],
    reportId: null,
  });
});

describe("First scan", () => {
  it("shows live region progress, the retry banner, findings, then the report button", async () => {
    renderWithProviders(<FirstScanScreen scanId={SCAN_ID} />);
    expect(await screen.findByRole("heading", { name: "Scanning your account" })).toBeVisible();
    const regions = await screen.findByRole("list", { name: "Regions" });
    expect(within(regions).getAllByRole("listitem")).toHaveLength(SCAN_REGIONS.length);
    await waitFor(() => expect(source.emit).not.toBeNull());
    expect(banner()).not.toBeInTheDocument();

    // One region fails, then a second: the banner counts and names them.
    emit(region(FLAKY[0], "failed"));
    expect(banner()).toHaveTextContent("1 region couldn't be scanned; retrying. (eu-north-1)");
    emit(region(FLAKY[1], "failed"));
    expect(banner()).toHaveTextContent(
      "2 regions couldn't be scanned; retrying. (eu-north-1, sa-east-1)",
    );

    // Retrying keeps the banner; the region cards say so.
    emit(...FLAKY.map((name) => region(name, "retrying")));
    expect(banner()).toHaveTextContent(/^2 regions/);
    expect(within(regions).getAllByText("retrying")).toHaveLength(2);

    // A finding shows up while the scan is still running.
    const finding = FINDINGS.find((f) => f.status === "open");
    if (!finding) throw new Error("fixtures need at least one open finding");
    emit({ type: "finding", finding: summary(finding) });
    expect(screen.getByRole("heading", { name: /^Found/ })).toBeVisible();

    // The first retry succeeds: one region left in the banner.
    emit(region(FLAKY[0], "done"));
    expect(banner()).toHaveTextContent("1 region couldn't be scanned; retrying. (sa-east-1)");

    // Every region finishes: no banner, but the scan is not complete until the source says so.
    emit(...SCAN_REGIONS.map((name) => region(name, "done")));
    expect(banner()).not.toBeInTheDocument();
    expect(screen.getByRole("progressbar")).toHaveAttribute("aria-valuenow", "100");
    expect(screen.getByRole("heading", { name: "Scanning your account" })).toBeVisible();
    expect(screen.queryByRole("link", { name: /View your report/ })).not.toBeInTheDocument();

    emit({ type: "complete", status: "complete", failedRegions: [] });
    expect(screen.getByRole("link", { name: /View your report/ })).toHaveAttribute("href", "/app");
    expect(screen.getByRole("heading", { name: "Your first scan is done" })).toBeVisible();
    expect(screen.getByRole("progressbar")).toHaveAttribute("aria-valuenow", "100");
    expect(screen.getByRole("heading", { name: /^Found \(/ })).toHaveTextContent("(1)");
    expect(await screen.findByText(/Connected to/)).toHaveTextContent(/Connected to \S/);
  });

  it("shows an error with a way out when the scan id is missing or unknown", async () => {
    renderWithProviders(<FirstScanScreen scanId="9a1b2c3d-0000-4000-8000-0000000000ff" />);
    expect(await screen.findByRole("link", { name: "Go to your dashboard" })).toHaveAttribute(
      "href",
      "/app",
    );
  });
});
