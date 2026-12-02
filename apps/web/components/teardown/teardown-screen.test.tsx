import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { nav, navigationMock } from "@/test/navigation";
import { renderWithProviders } from "@/test/render";
import { TeardownScreen } from "./teardown-screen";

vi.mock("next/navigation", () => navigationMock());

beforeEach(() => {
  nav.pathname = "/app/teardown";
  nav.search = new URLSearchParams();
  nav.replace.mockReset();
  // Simulate the router: replacing the URL updates the search params.
  nav.replace.mockImplementation((url: string) => {
    nav.search = new URLSearchParams(url.split("?")[1] ?? "");
  });
});

describe("Teardown", () => {
  it("runs a check, lists leftovers in a safe delete order, and re-checks one", async () => {
    const user = userEvent.setup();
    const { rerender } = renderWithProviders(<TeardownScreen />);
    await user.click(await screen.findByRole("button", { name: "Check the whole account" }));
    await waitFor(() => expect(nav.replace).toHaveBeenCalled(), { timeout: 3000 });
    rerender(<TeardownScreen />);

    const list = await screen.findByRole("list", { name: "Teardown checklist" });
    const rows = within(list).getAllByRole("listitem");
    // EC2 node before the EKS cluster before the NAT gateway.
    const order = rows.map((r) => r.textContent ?? "");
    expect(order.findIndex((t) => t.includes("i-08c4e1b7a92f"))).toBeLessThan(
      order.findIndex((t) => t.includes("eks-workshop-demo")),
    );
    expect(order.findIndex((t) => t.includes("eks-workshop-demo"))).toBeLessThan(
      order.findIndex((t) => t.includes("nat-0f3a91c2d7")),
    );
    expect(screen.getByRole("region", { name: "Still burning" })).toHaveTextContent(
      /\$148– to \$153\/mo/,
    );

    await user.click(within(list).getByRole("button", { name: /Re-check .*nat-0f3a91c2d7/ }));
    await waitFor(() => expect(nav.replace).toHaveBeenCalledTimes(2), { timeout: 4000 });
  });

  it("shows the all-clean badge when nothing is left", async () => {
    const { db } = await import("@/lib/mocks/db");
    db.resources = db.resources.map((r) => ({ ...r, estimatedMonthlyCents: 0 }));
    const user = userEvent.setup();
    const { rerender } = renderWithProviders(<TeardownScreen />);
    await user.click(await screen.findByRole("button", { name: "Check the whole account" }));
    await waitFor(() => expect(nav.replace).toHaveBeenCalled(), { timeout: 3000 });
    rerender(<TeardownScreen />);
    expect(
      await screen.findByText(/All clean\. Nothing from this check is still running/),
    ).toBeInTheDocument();
  });
});
