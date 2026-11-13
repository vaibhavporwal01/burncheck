// Must load before modules that import next/navigation (vi.mock is hoisted).
import { nav, navigationMock } from "@/test/navigation";
import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { connectTiming } from "@/lib/api/hooks";
import policy from "@/lib/generated/readonly-policy.json";
import { db } from "@/lib/mocks/db";
import { renderWithProviders } from "@/test/render";
import { ConnectScreen, maskExternalId } from "./connect-screen";

vi.mock("next/navigation", () => navigationMock());

beforeEach(() => {
  nav.push.mockReset();
  connectTiming.pollMs = 50;
  connectTiming.fallbackAfterMs = 120_000;
  db.connectDelayMs = 60_000; // stays pending unless a test says otherwise
});

describe("maskExternalId", () => {
  it("shows only the start and end", () => {
    expect(maskExternalId("bc_9Kx2abcdefghijklmnopqrstuvwxyzQm4T")).toBe("bc_9Kx2…Qm4T");
  });
});

describe("Connect AWS", () => {
  it("creates a pending link and shows the CloudFormation launch, ExternalId and policy facts", async () => {
    renderWithProviders(<ConnectScreen />);
    const launch = await screen.findByRole("link", { name: /Open AWS CloudFormation/ });
    expect(launch.getAttribute("href")).toMatch(
      /^https:\/\/console\.aws\.amazon\.com\/cloudformation\//,
    );
    expect(launch).toHaveAttribute("target", "_blank");
    expect(launch).toHaveAttribute("rel", "noopener noreferrer");

    const pending = db.links.find((l) => l.status === "pending")!;
    expect(screen.getByText(maskExternalId(pending.externalId))).toBeInTheDocument();
    expect(screen.queryByText(pending.externalId)).not.toBeInTheDocument();
    expect(screen.getByText("WAITING_FOR_STACK")).toBeInTheDocument();

    // Count and SHA come from the template, never hardcoded (CLAUDE.md rule 1).
    const facts = screen.getByRole("region", { name: "Policy details" });
    expect(facts).toHaveTextContent(`${policy.count} read-only actions`);
    expect(facts).toHaveTextContent(policy.sha256.slice(0, 4));
  });

  it("reuses an existing pending link instead of creating another", async () => {
    renderWithProviders(<ConnectScreen />);
    await screen.findByRole("link", { name: /Open AWS CloudFormation/ });
    const count = db.links.length;
    renderWithProviders(<ConnectScreen />);
    await waitFor(() =>
      expect(screen.getAllByRole("link", { name: /Open AWS CloudFormation/ })).toHaveLength(2),
    );
    expect(db.links).toHaveLength(count);
  });

  it("connects by itself, shows the account alias, then starts the first scan", async () => {
    db.connectDelayMs = 0;
    renderWithProviders(<ConnectScreen />);
    expect(await screen.findByText(/Connected to student-project/)).toBeInTheDocument();
    expect(screen.getByText("(7788 •••• 1122)")).toBeInTheDocument();
    await waitFor(() =>
      expect(nav.push).toHaveBeenCalledWith(expect.stringMatching(/^\/connect\/scan\?id=/)),
    );
  });

  it("manual fallback: validates 12 digits, one generic error, then connects", async () => {
    const user = userEvent.setup();
    renderWithProviders(<ConnectScreen />);
    await user.click(
      await screen.findByRole("button", { name: /Paste your 12-digit account ID instead/ }),
    );
    const input = screen.getByLabelText("Your 12-digit AWS account ID");

    await user.type(input, "12345");
    await user.click(screen.getByRole("button", { name: "Connect" }));
    expect(screen.getByRole("alert")).toHaveTextContent("exactly 12 digits");

    await user.clear(input);
    await user.type(input, "0000 0000 0000");
    await user.click(screen.getByRole("button", { name: "Connect" }));
    expect(
      await screen.findByText(/We couldn't connect to that account/, {}, { timeout: 3000 }),
    ).toBeInTheDocument();

    await user.clear(input);
    await user.type(input, "123456789012");
    await user.click(screen.getByRole("button", { name: "Connect" }));
    expect(
      await screen.findByText(/Connected to student-project/, {}, { timeout: 3000 }),
    ).toBeInTheDocument();
  });

  it("rate-limits manual verify after 5 tries an hour", async () => {
    db.verifyAttempts = [1, 2, 3, 4, 5].map(() => Date.now());
    const user = userEvent.setup();
    renderWithProviders(<ConnectScreen />);
    await user.click(
      await screen.findByRole("button", { name: /Paste your 12-digit account ID instead/ }),
    );
    await user.type(screen.getByLabelText("Your 12-digit AWS account ID"), "123456789012");
    await user.click(screen.getByRole("button", { name: "Connect" }));
    expect(await screen.findByText(/Too many tries/)).toBeInTheDocument();
  });

  it("makes the fallback prominent after 2 minutes", async () => {
    connectTiming.fallbackAfterMs = 30;
    renderWithProviders(<ConnectScreen />);
    expect(await screen.findByText(/Still waiting after 2 minutes\?/)).toBeInTheDocument();
  });

  it("explains every permission in plain English", async () => {
    const user = userEvent.setup();
    renderWithProviders(<ConnectScreen />);
    const box = screen.getByRole("region", { name: /What this role can and can't do/ });
    await user.click(within(box).getByText(`See all ${policy.count} permissions in plain English`));
    expect(within(box).getByText("Find NAT gateways")).toBeVisible();
    expect(within(box).getByText("ec2:DescribeNatGateways")).toBeVisible();
  });
});
