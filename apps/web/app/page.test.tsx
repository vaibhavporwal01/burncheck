import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import Landing from "./page";

describe("Landing", () => {
  it("renders the hero and primary action", () => {
    render(<Landing />);
    expect(
      screen.getByRole("heading", { level: 1, name: "Find what is burning your AWS credits." }),
    ).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Scan my AWS account" })).toHaveAttribute(
      "href",
      "/signin?next=/connect",
    );
    expect(screen.getByRole("link", { name: "Sign in" })).toHaveAttribute("href", "/signin");
  });

  it("formats prices with formatMoney (whole dollars at or above $10)", () => {
    render(<Landing />);
    expect(screen.getAllByText("$73").length).toBeGreaterThan(0);
    expect(screen.getByText("$8.00")).toBeInTheDocument();
    expect(screen.queryByText("$73.00")).not.toBeInTheDocument();
  });

  it("never hardcodes the permission count (CLAUDE.md rule 1)", () => {
    const { container } = render(<Landing />);
    expect(container.textContent).not.toMatch(
      /\b\d+\s+(read-only\s+)?(list and describe\s+)?actions\b/i,
    );
  });

  it("says it is not affiliated with AWS", () => {
    render(<Landing />);
    expect(screen.getByText(/Not affiliated with Amazon Web Services/)).toBeInTheDocument();
  });
});
