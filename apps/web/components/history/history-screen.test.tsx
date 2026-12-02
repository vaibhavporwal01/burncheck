import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { navigationMock } from "@/test/navigation";
import { renderWithProviders } from "@/test/render";
import { HistoryScreen } from "./history-screen";

vi.mock("next/navigation", () => navigationMock());

describe("History", () => {
  it("shows burn now, peak, $ saved and score", async () => {
    renderWithProviders(<HistoryScreen />);
    expect(await screen.findByRole("region", { name: "Burn now" })).toHaveTextContent(
      /\$148– to \$153\/mo/,
    );
    expect(screen.getByRole("region", { name: "Saved" })).toHaveTextContent("$51/mo");
    expect(screen.getByRole("region", { name: "Score" })).toHaveTextContent("41/100");
    expect(screen.getByRole("region", { name: "Score" })).toHaveTextContent("was 78");
  });

  it("renders the credits runway chart with a data table alternative", async () => {
    const user = userEvent.setup();
    renderWithProviders(<HistoryScreen />);
    expect(
      await screen.findByRole("img", { name: /Credits remaining over time/ }),
    ).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Table" }));
    const table = screen.getByRole("table", { name: "History data" });
    expect(within(table).getAllByText(/\(projected\)/).length).toBeGreaterThan(0);
    expect(within(table).getAllByText("$142.18").length).toBeGreaterThan(0);
  });

  it("lists fixed and verified findings with what they save", async () => {
    renderWithProviders(<HistoryScreen />);
    const section = await screen.findByRole("region", { name: /Fixed and verified/ });
    expect(within(section).getAllByText("Verified")).toHaveLength(3);
    expect(within(section).getByText("SageMaker notebook running")).toBeInTheDocument();
  });

  it("switches range", async () => {
    const user = userEvent.setup();
    renderWithProviders(<HistoryScreen />);
    await screen.findByRole("region", { name: "Burn now" });
    await user.click(screen.getByRole("radio", { name: "90 days" }));
    expect(screen.getByRole("radio", { name: "90 days" })).toHaveAttribute("aria-checked", "true");
  });
});
