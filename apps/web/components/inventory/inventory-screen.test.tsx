import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useRegionStore } from "@/lib/stores/region";
import { nav, navigationMock } from "@/test/navigation";
import { renderWithProviders } from "@/test/render";
import { InventoryScreen } from "./inventory-screen";

vi.mock("next/navigation", () => navigationMock());

beforeEach(() => {
  nav.pathname = "/app/inventory";
  nav.search = new URLSearchParams();
  nav.replace.mockClear();
  useRegionStore.setState({ region: null });
});

const bodyRows = () => within(screen.getAllByRole("rowgroup")[1]!).getAllByRole("row");

describe("Inventory", () => {
  it("lists every resource with the most expensive first and a total", async () => {
    renderWithProviders(<InventoryScreen />);
    await waitFor(() => expect(bodyRows().length).toBe(40));
    expect(bodyRows()[0]).toHaveTextContent("eks-workshop-demo");
    expect(bodyRows()[0]).toHaveTextContent("$73");
    expect(screen.getByText("40 resources")).toBeInTheDocument();
  });

  it("filters by service", async () => {
    const user = userEvent.setup();
    renderWithProviders(<InventoryScreen />);
    await waitFor(() => expect(bodyRows().length).toBe(40));
    await user.click(screen.getByRole("button", { name: /Service filter/ }));
    await user.click(await screen.findByRole("menuitemcheckbox", { name: "Lambda" }));
    await user.keyboard("{Escape}");
    await waitFor(() => expect(bodyRows().length).toBe(10));
    for (const row of bodyRows()) expect(row).toHaveTextContent("Lambda");
  });

  it("applies the top-bar region scope", async () => {
    useRegionStore.setState({ region: "eu-west-1" });
    renderWithProviders(<InventoryScreen />);
    await waitFor(() =>
      expect(bodyRows().every((r) => r.textContent?.includes("eu-west-1"))).toBe(true),
    );
  });

  it("sorts on the server by $/month ascending", async () => {
    const user = userEvent.setup();
    renderWithProviders(<InventoryScreen />);
    await waitFor(() => expect(bodyRows().length).toBe(40));
    await user.click(screen.getByRole("button", { name: /\$ \/ month/ })); // desc -> asc
    await waitFor(() => expect(bodyRows().at(-1)).toHaveTextContent("eks-workshop-demo"));
  });

  it("reads ?q= and shows an empty state with clear when nothing matches", async () => {
    nav.search = new URLSearchParams("q=nothing-like-this");
    const user = userEvent.setup();
    renderWithProviders(<InventoryScreen />);
    expect(await screen.findByText("No resources match these filters")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Clear filters" }));
    expect(nav.replace).toHaveBeenCalledWith("/app/inventory");
  });
});

describe("Inventory: Group by project", () => {
  it("groups resources into AI-named projects plus 'Not in a project'", async () => {
    nav.search = new URLSearchParams("view=projects");
    renderWithProviders(<InventoryScreen />);
    const eks = await screen.findByRole("rowgroup", { name: "EKS workshop lab" });
    await waitFor(() => expect(within(eks).getAllByRole("row")).toHaveLength(5)); // header + 4
    expect(within(eks).getByText("$140/mo")).toBeInTheDocument();
    expect(within(eks).getByText(/same CloudFormation stack/)).toBeInTheDocument();
    expect(screen.getByRole("rowgroup", { name: "Resume website" })).toHaveTextContent("$0");
    expect(screen.getByRole("rowgroup", { name: "Not in a project" })).toBeInTheDocument();
  });

  it("collapses a group and switches back to the flat list", async () => {
    nav.search = new URLSearchParams("view=projects");
    const user = userEvent.setup();
    renderWithProviders(<InventoryScreen />);
    const toggle = await screen.findByRole("button", { name: /EKS workshop lab/ });
    await waitFor(() =>
      expect(
        within(screen.getByRole("rowgroup", { name: "EKS workshop lab" })).getAllByRole("row"),
      ).toHaveLength(5),
    );
    await user.click(toggle);
    expect(toggle).toHaveAttribute("aria-expanded", "false");
    expect(
      within(screen.getByRole("rowgroup", { name: "EKS workshop lab" })).getAllByRole("row"),
    ).toHaveLength(1);
    await user.click(screen.getByRole("radio", { name: "Flat list" }));
    expect(nav.replace).toHaveBeenCalledWith("/app/inventory");
  });
});
