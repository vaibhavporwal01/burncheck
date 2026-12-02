import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { db } from "@/lib/mocks/db";
import { nav, navigationMock } from "@/test/navigation";
import { renderWithProviders } from "@/test/render";
import { FindingDetail } from "./finding-detail";

vi.mock("next/navigation", () => navigationMock());

const NAT = "0b6e1d3a-0000-4000-8000-000000000003";
const ROOT_MFA = "0b6e1d3a-0000-4000-8000-000000000005";

beforeEach(() => {
  nav.params = { id: NAT };
});

describe("Finding detail", () => {
  it("shows what it is, cost, fix steps with a copyable reviewed CLI command", async () => {
    renderWithProviders(<FindingDetail />);
    expect(
      await screen.findByRole("heading", { level: 1, name: "NAT gateway running in us-east-1" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("region", { name: "Costs you" })).toHaveTextContent(
      /\$33– to \$37\/mo/,
    );
    expect(screen.getByText("Review before running")).toBeInTheDocument();
    expect(screen.getByText(/aws ec2 delete-nat-gateway/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Copy command/ })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Open in AWS console/ })).toHaveAttribute(
      "rel",
      "noopener noreferrer",
    );
  });

  it("has no 'mark fixed' action: only re-check can make it Fixed", async () => {
    const user = userEvent.setup();
    renderWithProviders(<FindingDetail />);
    await screen.findByRole("heading", { level: 1 });
    expect(screen.queryByRole("button", { name: /^mark (as )?fixed/i })).not.toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "I fixed it, re-check" }));
    expect(
      await screen.findByText(/Fixed and verified by re-check/, {}, { timeout: 3000 }),
    ).toBeInTheDocument();
    expect(db.findings.find((f) => f.id === NAT)?.status).toBe("fixed");
  });

  it("says 'still there' when the re-check fails", async () => {
    nav.params = { id: ROOT_MFA };
    const user = userEvent.setup();
    renderWithProviders(<FindingDetail />);
    await user.click(await screen.findByRole("button", { name: "I fixed it, re-check" }));
    expect(await screen.findByText("Still there", {}, { timeout: 3000 })).toBeInTheDocument();
    expect(db.findings.find((f) => f.id === ROOT_MFA)?.status).toBe("open");
  });

  it("'Mark as expected' requires a reason, then snoozes (not fixes)", async () => {
    const user = userEvent.setup();
    renderWithProviders(<FindingDetail />);
    await user.click(await screen.findByRole("button", { name: "Mark as expected" }));
    const dialog = await screen.findByRole("dialog", { name: "Mark as expected" });
    await user.click(screen.getAllByRole("button", { name: "Mark as expected" }).at(-1)!);
    expect(await screen.findByText("Tell us why this is expected.")).toBeInTheDocument();

    await user.type(screen.getByLabelText("Why is it expected?"), "My project server");
    await user.click(screen.getAllByRole("button", { name: "Mark as expected" }).at(-1)!);
    await waitFor(() => expect(dialog).not.toBeInTheDocument());
    expect(db.findings.find((f) => f.id === NAT)).toMatchObject({
      status: "snoozed",
      snooze: { reason: "My project server" },
    });
  });

  it("reports a wrong finding without the resource name by default", async () => {
    const user = userEvent.setup();
    const seeded = db.wrongReports.length;
    renderWithProviders(<FindingDetail />);
    await user.click(await screen.findByRole("button", { name: "Report wrong finding" }));
    await user.type(await screen.findByLabelText(/What's wrong/), "It is in use");
    await user.click(screen.getByRole("button", { name: "Send report" }));
    await waitFor(() => expect(db.wrongReports).toHaveLength(seeded + 1));
    expect(db.wrongReports.at(-1)).toMatchObject({
      checkId: "burner.nat_gateway",
      region: "us-east-1",
      note: "It is in use",
      resourceName: null,
    });
  });

  it("shows 'not found' for an unknown or foreign finding (404)", async () => {
    nav.params = { id: "00000000-0000-4000-8000-000000000000" };
    renderWithProviders(<FindingDetail />);
    expect(await screen.findByText("We couldn't find this finding")).toBeInTheDocument();
  });
});
