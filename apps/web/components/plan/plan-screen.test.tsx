import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { db } from "@/lib/mocks/db";
import { PREVIEW_URL } from "@/lib/mocks/fixtures-extra";
import { nav, navigationMock } from "@/test/navigation";
import { renderWithProviders } from "@/test/render";
import { hourlyRate, PlanScreen } from "./plan-screen";

vi.mock("next/navigation", () => navigationMock());

beforeEach(() => nav.push.mockClear());

describe("hourlyRate", () => {
  it("derives per-unit $/hour from integer cents", () => {
    expect(hourlyRate(7300, 1)).toBe("0.1000");
    expect(hourlyRate(6074, 2)).toBe("0.0416");
    expect(hourlyRate(3285, 1)).toBe("0.0450");
  });
});

describe("Plan", () => {
  it("validates the link before calling the AI", async () => {
    const user = userEvent.setup();
    renderWithProviders(<PlanScreen />);
    await user.type(screen.getByLabelText("Tutorial link"), "http://not-https.example");
    await user.click(screen.getByRole("button", { name: "Estimate cost" }));
    expect(screen.getByRole("alert")).toHaveTextContent("https://");
  });

  it("estimates, saves as plan, then checks the cleanup (no runway on this screen)", async () => {
    const user = userEvent.setup();
    renderWithProviders(<PlanScreen />);
    await user.type(screen.getByLabelText("Tutorial link"), PREVIEW_URL);
    await user.click(screen.getByRole("button", { name: "Estimate cost" }));

    expect(
      await screen.findByRole("region", { name: "If left running" }, { timeout: 4000 }),
    ).toHaveTextContent("$186/mo");
    expect(screen.getByRole("region", { name: "For a 3-hour session" })).toHaveTextContent("$0.77");
    expect(screen.queryByText(/days/)).not.toBeInTheDocument();
    expect(screen.getByText("Use public subnets")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Check my cleanup/ })).toBeDisabled();

    await user.click(screen.getByRole("button", { name: /Save as plan/ }));
    expect(await screen.findByRole("button", { name: /Saved/ })).toBeDisabled();
    expect(db.plans).toHaveLength(1);

    await user.click(screen.getByRole("button", { name: /Check my cleanup/ }));
    await vi.waitFor(
      () => expect(nav.push).toHaveBeenCalledWith(expect.stringMatching(/^\/app\/teardown\?id=/)),
      {
        timeout: 3000,
      },
    );
  });

  it("says it couldn't parse instead of guessing", async () => {
    const user = userEvent.setup();
    renderWithProviders(<PlanScreen />);
    await user.type(screen.getByLabelText("Tutorial link"), "https://example.com/unparseable-post");
    await user.click(screen.getByRole("button", { name: "Estimate cost" }));
    expect(await screen.findByText(/We never guess/, {}, { timeout: 4000 })).toBeInTheDocument();
  });
});
