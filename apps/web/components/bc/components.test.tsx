import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Tooltip } from "radix-ui";
import { beforeEach, describe, expect, it } from "vitest";
import { Button } from "@/components/ui/button";
import { useCurrencyStore } from "@/lib/stores/currency";
import { CurrencyToggle } from "./currency-toggle";
import { DataTable, type Column } from "./data-table";
import { FxRateProvider, Money } from "./money";
import { SeverityBadge } from "./severity-badge";

describe("Button", () => {
  it("defaults to type=button and applies the variant", () => {
    render(<Button variant="mint">I fixed it, re-check</Button>);
    const btn = screen.getByRole("button", { name: "I fixed it, re-check" });
    expect(btn).toHaveAttribute("type", "button");
    expect(btn.className).toContain("bg-mint");
    expect(btn.className).toContain("text-on-brand");
  });

  it("renders the child element with asChild", () => {
    render(
      <Button asChild variant="primary">
        <a href="/app">Go</a>
      </Button>,
    );
    const link = screen.getByRole("link", { name: "Go" });
    expect(link.className).toContain("bg-ember");
    expect(link).not.toHaveAttribute("type");
  });
});

describe("SeverityBadge", () => {
  it.each([
    ["critical", "Critical", "bg-red-soft"],
    ["high", "High", "bg-ember-soft"],
    ["medium", "Medium", "bg-amber-soft"],
    ["low", "Low", "bg-blue-soft"],
    ["fixed", "Fixed", "bg-mint-soft"],
  ] as const)("%s shows its label and colour", (severity, label, cls) => {
    render(<SeverityBadge severity={severity} />);
    const el = screen.getByText(label);
    expect(el.className).toContain(cls);
  });
});

describe("CurrencyToggle and Money", () => {
  beforeEach(() => {
    localStorage.clear();
    useCurrencyStore.setState({ userId: "anon", byUser: {} });
  });

  function renderWithRate(ui: React.ReactNode) {
    return render(
      <Tooltip.Provider>
        <FxRateProvider rate={84}>{ui}</FxRateProvider>
      </Tooltip.Provider>,
    );
  }

  it("defaults to USD and switches every amount to INR", async () => {
    renderWithRate(
      <>
        <CurrencyToggle />
        <Money cents={14833} />
      </>,
    );
    expect(screen.getByRole("radio", { name: "US dollars" })).toHaveAttribute(
      "aria-checked",
      "true",
    );
    expect(screen.getByText("$148")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("radio", { name: /Indian rupees/ }));
    expect(screen.getByText("₹12,460")).toBeInTheDocument();
    expect(localStorage.getItem("bc-currency")).toContain('"anon":"INR"');
  });

  it("restores the saved choice on rehydrate", async () => {
    localStorage.setItem(
      "bc-currency",
      JSON.stringify({ state: { byUser: { anon: "INR" } }, version: 1 }),
    );
    await useCurrencyStore.persist.rehydrate();
    expect(useCurrencyStore.getState().byUser.anon).toBe("INR");
  });

  it("keeps the choice per user", async () => {
    renderWithRate(<CurrencyToggle />);
    await userEvent.click(screen.getByRole("radio", { name: /Indian rupees/ }));
    useCurrencyStore.getState().setUser("someone-else");
    expect(useCurrencyStore.getState().byUser["someone-else"]).toBeUndefined();
  });

  it("falls back to USD while the rate is unknown", () => {
    useCurrencyStore.setState({ byUser: { anon: "INR" } });
    render(<Money cents={845} />);
    expect(screen.getByText("$8.45")).toBeInTheDocument();
  });
});

describe("DataTable", () => {
  type Row = { id: string; name: string; cents: number };
  const rows: Row[] = [
    { id: "a", name: "alpha", cents: 100 },
    { id: "b", name: "bravo", cents: 300 },
    { id: "c", name: "charlie", cents: 200 },
  ];
  const cols: Column<Row>[] = [
    { id: "name", header: "Name", cell: (r) => r.name },
    { id: "cost", header: "Cost", cell: (r) => String(r.cents), sortValue: (r) => r.cents },
  ];

  const names = () =>
    within(screen.getAllByRole("rowgroup")[1]!)
      .getAllByRole("row")
      .map((r) => r.firstElementChild?.textContent);

  it("sorts by a column from the keyboard and reports aria-sort", async () => {
    render(<DataTable caption="Rows" columns={cols} rows={rows} rowKey={(r) => r.id} />);
    expect(names()).toEqual(["alpha", "bravo", "charlie"]);

    const sortBtn = screen.getByRole("button", { name: "Cost" });
    sortBtn.focus();
    await userEvent.keyboard("{Enter}");
    expect(names()).toEqual(["bravo", "charlie", "alpha"]);
    expect(screen.getByRole("columnheader", { name: "Cost" })).toHaveAttribute(
      "aria-sort",
      "descending",
    );

    await userEvent.keyboard("{Enter}");
    expect(names()).toEqual(["alpha", "charlie", "bravo"]);
    expect(screen.getByRole("columnheader", { name: "Cost" })).toHaveAttribute(
      "aria-sort",
      "ascending",
    );
  });
});
