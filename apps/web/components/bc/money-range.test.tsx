import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { MoneyRange } from "./money-range";
import { RunwayBasis } from "./runway-basis";

describe("MoneyRange", () => {
  it("shows one amount when the cost is exact", () => {
    const { container } = render(
      <MoneyRange cents={818} range={{ minCents: 818, maxCents: 818 }} perMonth />,
    );
    expect(container).toHaveTextContent(/^\$8\.18\/mo$/);
  });

  it("shows both ends, never the low end alone, with /mo once", () => {
    const { container } = render(
      <MoneyRange cents={3285} range={{ minCents: 3285, maxCents: 3735 }} perMonth />,
    );
    expect(container).toHaveTextContent(/^\$33– to \$37\/mo$/);
    // The dash is hidden from screen readers, which hear "to".
    expect(screen.getByText("–")).toHaveAttribute("aria-hidden");
    expect(screen.getByText("to")).toHaveClass("sr-only");
  });

  it("falls back to the cents when there is no range", () => {
    const { container } = render(<MoneyRange cents={14837} />);
    expect(container).toHaveTextContent(/^\$148$/);
  });
});

describe("RunwayBasis", () => {
  it("labels a runway projected from the high end of the burn", () => {
    const { container } = render(
      <RunwayBasis runway={{ burnBasis: "rangeHigh", dailyBurnCents: 503 }} />,
    );
    expect(container).toHaveTextContent("Based on the high end of your burn ($5.03/day)");
  });

  it("says nothing when the burn is exact", () => {
    const { container } = render(
      <RunwayBasis runway={{ burnBasis: "exact", dailyBurnCents: 493 }} />,
    );
    expect(container).toBeEmptyDOMElement();
  });
});
