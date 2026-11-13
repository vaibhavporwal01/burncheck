import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { describe, expect, it, vi } from "vitest";
import { db, me } from "@/lib/mocks/db";
import { server } from "@/lib/mocks/node";
import { navigationMock } from "@/test/navigation";
import { renderWithProviders } from "@/test/render";
import { AdminScreen } from "./admin-screen";

vi.mock("next/navigation", () => navigationMock());

describe("Admin", () => {
  it("shows users, scan failures, AI spend and kill switch status", async () => {
    renderWithProviders(<AdminScreen />);
    expect(await screen.findByRole("region", { name: "Users" })).toHaveTextContent("6");
    expect(screen.getByRole("region", { name: "AI spend today" })).toHaveTextContent("$0.36");
    expect(screen.getByText("burner.opensearch_serverless")).toBeInTheDocument();
    expect(screen.getByText("Armed, not triggered")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /kill switch/i })).not.toBeInTheDocument();
  });

  it("reviews wrong-finding reports", async () => {
    const user = userEvent.setup();
    renderWithProviders(<AdminScreen />);
    const card = await screen.findByRole("region", { name: /Wrong finding reports/ });
    await waitFor(() =>
      expect(within(card).getAllByRole("button", { name: "Dismiss" })).toHaveLength(2),
    );
    await user.click(within(card).getAllByRole("button", { name: "Dismiss" })[0]!);
    await waitFor(() => expect(db.wrongReports.filter((r) => r.status === "open")).toHaveLength(1));
  });

  it("is not found for non-admins", async () => {
    server.use(http.get("*/v1/me", () => HttpResponse.json({ ...me, isAdmin: false })));
    renderWithProviders(<AdminScreen />);
    expect(await screen.findByText("We couldn't find this page")).toBeInTheDocument();
  });
});
