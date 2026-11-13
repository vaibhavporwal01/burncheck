import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { describe, expect, it, vi } from "vitest";
import { db } from "@/lib/mocks/db";
import { server } from "@/lib/mocks/node";
import { navigationMock } from "@/test/navigation";
import { renderWithProviders } from "@/test/render";
import { ActNowScreen } from "./act-now-screen";

vi.mock("next/navigation", () => navigationMock());

describe("Act now", () => {
  it("shows ordered steps and saves ticks, but ticking alone never resolves it", async () => {
    const user = userEvent.setup();
    renderWithProviders(<ActNowScreen />);
    expect(
      await screen.findByRole("heading", { name: "An access key in your account was exposed" }),
    ).toBeInTheDocument();
    expect(screen.getByText("0 of 4 done")).toBeInTheDocument();

    await user.click(screen.getByLabelText("1. Deactivate the key"));
    await waitFor(() => expect(screen.getByText("1 of 4 done")).toBeInTheDocument());
    expect(db.incidents[0]!.steps[0]!.done).toBe(true);
    expect(db.incidents[0]!.status).toBe("open");
    expect(screen.getByText("Review before running")).toBeInTheDocument();
  });

  it("re-check is the way out", async () => {
    const user = userEvent.setup();
    renderWithProviders(<ActNowScreen />);
    await user.click(await screen.findByRole("button", { name: "Re-check account" }));
    await waitFor(
      () => expect(screen.getByRole("button", { name: "Re-check account" })).toBeEnabled(),
      { timeout: 3000 },
    );
    expect(db.findings.find((f) => f.checkId === "security.leaked_key_quarantine")?.status).toBe(
      "open",
    );
  });

  it("shows a calm empty state with no incidents", async () => {
    server.use(http.get("*/v1/act-now", () => HttpResponse.json({ items: [] })));
    renderWithProviders(<ActNowScreen />);
    expect(await screen.findByText("No critical incidents")).toBeInTheDocument();
  });
});
