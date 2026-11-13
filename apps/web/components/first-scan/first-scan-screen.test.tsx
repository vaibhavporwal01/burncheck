// Must load before modules that import next/navigation (vi.mock is hoisted).
import { navigationMock } from "@/test/navigation";
import { screen, waitFor, within } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { LINK_ID } from "@/lib/mocks/fixtures";
import { db } from "@/lib/mocks/db";
import { scanTiming } from "@/lib/scan/progress";
import { renderWithProviders } from "@/test/render";
import { FirstScanScreen } from "./first-scan-screen";

vi.mock("next/navigation", () => navigationMock());

const SCAN_ID = "9a1b2c3d-0000-4000-8000-000000000001";
const tick = scanTiming.tickMs;

beforeEach(() => {
  scanTiming.tickMs = 8;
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
afterEach(() => {
  scanTiming.tickMs = tick;
});

describe("First scan", () => {
  it("shows live region progress, the retry banner, findings, then the report button", async () => {
    const banners = new Set<string>();
    const observer = new MutationObserver(() => {
      const t = screen.queryByText(/couldn.t be scanned; retrying/)?.textContent;
      if (t) banners.add(t.replace(/\s*\(.*\)$/, ""));
    });
    observer.observe(document.body, { subtree: true, childList: true, characterData: true });
    renderWithProviders(<FirstScanScreen scanId={SCAN_ID} />);
    expect(await screen.findByRole("heading", { name: "Scanning your account" })).toBeVisible();
    expect(
      within(await screen.findByRole("list", { name: "Regions" })).getAllByRole("listitem"),
    ).toHaveLength(17);

    // The banner is transient, so record every version of it rather than racing timers.
    await waitFor(() => expect(banners).toContain("2 regions couldn't be scanned; retrying."), {
      timeout: 5000,
    });

    const report = await screen.findByRole("link", { name: /View your report/ }, { timeout: 5000 });
    expect(report).toHaveAttribute("href", "/app");
    expect(screen.getByRole("heading", { name: "Your first scan is done" })).toBeVisible();
    expect(screen.getByRole("progressbar")).toHaveAttribute("aria-valuenow", "100");
    expect(screen.queryByText(/couldn.t be scanned/)).not.toBeInTheDocument();
    expect(screen.getByRole("heading", { name: /^Found \(/ })).toHaveTextContent(/\(\d+\)/);
    observer.disconnect();
    expect(screen.getByText(/Connected to/)).toHaveTextContent(/Connected to \S/);
  });

  it("shows an error with a way out when the scan id is missing or unknown", async () => {
    renderWithProviders(<FirstScanScreen scanId="9a1b2c3d-0000-4000-8000-0000000000ff" />);
    expect(await screen.findByRole("link", { name: "Go to your dashboard" })).toHaveAttribute(
      "href",
      "/app",
    );
  });
});
