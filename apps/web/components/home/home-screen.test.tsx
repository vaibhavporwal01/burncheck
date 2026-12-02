import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { describe, expect, it, vi } from "vitest";
import { server } from "@/lib/mocks/node";
import { navigationMock } from "@/test/navigation";
import { renderWithProviders } from "@/test/render";
import { HomeScreen } from "./home-screen";

vi.mock("next/navigation", () => navigationMock());

describe("Home", () => {
  it("shows score, burn, runway, savings and the critical banner", async () => {
    renderWithProviders(<HomeScreen />);
    expect(await screen.findByRole("region", { name: "Account score" })).toHaveTextContent(
      "41/100",
    );
    // The NAT gateway's data is unknown, so the burn is a range and the runway says so.
    expect(screen.getByRole("region", { name: "Monthly burn" })).toHaveTextContent(
      /\$148– to \$153\/mo/,
    );
    expect(screen.getByRole("region", { name: "Credits runway" })).toHaveTextContent(
      /Based on the high end of your burn \(\$5\.03\/day\)/,
    );
    expect(await screen.findByText("28")).toBeInTheDocument();
    expect(screen.getByRole("region", { name: "Saved this month" })).toHaveTextContent("$51");
    expect(screen.getByRole("alert")).toHaveTextContent("Access key flagged as exposed by AWS");
    expect(screen.getByRole("link", { name: /Act now/ })).toHaveAttribute("href", "/app/act-now");
  });

  it("lists open findings with the critical one first, then by $/month", async () => {
    renderWithProviders(<HomeScreen />);
    const list = await screen.findByRole("list", { name: "Findings" });
    const rows = within(list).getAllByRole("link");
    expect(rows).toHaveLength(10);
    expect(rows[0]).toHaveTextContent("Access key flagged");
    expect(rows[1]).toHaveTextContent("EKS cluster control plane running");
    expect(rows[1]).toHaveTextContent("$73");
  });

  it("filters by category tab", async () => {
    const user = userEvent.setup();
    renderWithProviders(<HomeScreen />);
    await user.click(await screen.findByRole("tab", { name: /Security/ }));
    expect(
      within(screen.getByRole("list", { name: "Findings" })).getAllByRole("link"),
    ).toHaveLength(3);
  });

  it("shows an error state with retry when the report fails", async () => {
    server.use(
      http.get("*/v1/reports/latest", () =>
        HttpResponse.json({ title: "Boom", status: 500 }, { status: 500 }),
      ),
    );
    renderWithProviders(<HomeScreen />);
    expect(await screen.findByText("Couldn't load your report")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Try again/ })).toBeInTheDocument();
  });

  it("shows the all-clean state when nothing is open", async () => {
    server.use(http.get("*/v1/findings", () => HttpResponse.json({ items: [], nextCursor: null })));
    renderWithProviders(<HomeScreen />);
    expect(await screen.findByText("All clean")).toBeInTheDocument();
  });
});
