import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { db } from "@/lib/mocks/db";
import { useCurrencyStore } from "@/lib/stores/currency";
import { nav, navigationMock } from "@/test/navigation";
import { renderWithProviders } from "@/test/render";
import { SettingsScreen } from "./settings-screen";

vi.mock("next/navigation", () => navigationMock());
vi.mock("next-themes", () => ({ useTheme: () => ({ theme: "dark", setTheme: vi.fn() }) }));

describe("Settings", () => {
  it("lists AWS accounts with masked ids and status", async () => {
    renderWithProviders(<SettingsScreen />);
    const accounts = await screen.findByRole("region", { name: /AWS accounts/ });
    await waitFor(() => expect(within(accounts).getByText("gbu-sbg-demo")).toBeInTheDocument());
    expect(within(accounts).getByText("4821 •••• 7731")).toBeInTheDocument();
    expect(within(accounts).getByText("Access removed")).toBeInTheDocument();
    expect(within(accounts).queryByText("482100007731")).not.toBeInTheDocument();
  });

  it("autosaves alert settings to the API", async () => {
    const user = userEvent.setup();
    renderWithProviders(<SettingsScreen />);
    await user.click(await screen.findByRole("switch", { name: "Push notifications" }));
    await waitFor(() => expect(db.settings.alerts.push).toBe(false));
    await user.selectOptions(screen.getByLabelText("Daily scan"), "09:00");
    await waitFor(() => expect(db.settings.scanTime).toBe("09:00"));
    await user.selectOptions(screen.getByLabelText("Credits runway warnings"), "At 7 days");
    await waitFor(() => expect(db.settings.alerts.runwayDays).toEqual([7]));
  });

  it("syncs display currency to the server and shows the FX rate", async () => {
    useCurrencyStore.setState({ userId: "anon", byUser: {} });
    const user = userEvent.setup();
    renderWithProviders(<SettingsScreen />);
    await user.click(await screen.findByRole("radio", { name: /Indian rupees/ }));
    await waitFor(() => expect(db.settings.displayCurrency).toBe("INR"));
    expect(await screen.findByText(/1 USD = ₹84\.00/)).toBeInTheDocument();
  });

  it("never hardcodes the permission count (CLAUDE.md rule 1)", async () => {
    const { container } = renderWithProviders(<SettingsScreen />);
    await screen.findByRole("region", { name: "Access" });
    expect(container.textContent).not.toMatch(/\b\d+\s+read-only actions\b/i);
  });

  it("deletes the account only after typing 'delete'", async () => {
    const user = userEvent.setup();
    renderWithProviders(<SettingsScreen />);
    await user.click(await screen.findByRole("button", { name: /Delete account and all data/ }));
    const go = screen.getByRole("button", { name: "Delete everything" });
    expect(go).toBeDisabled();
    await user.type(screen.getByLabelText(/to confirm/), "delete");
    await user.click(go);
    await waitFor(() => expect(nav.push).toHaveBeenCalledWith("/"));
    expect(db.deleted).toBe(true);
  });
});
