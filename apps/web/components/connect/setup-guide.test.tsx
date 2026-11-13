import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { LINK_ID, MOCK_SCANNER_ROLE_ARN } from "@/lib/mocks/fixtures";
import { db } from "@/lib/mocks/db";
import policy from "@/lib/generated/readonly-policy.json";
import { renderWithProviders } from "@/test/render";
import { permissionsPolicyJson, SetupGuide } from "./setup-guide";

function link() {
  return db.links.find((l) => l.id === LINK_ID)!;
}

describe("Setup guide drawer", () => {
  it("opens from the card, shows the CloudFormation steps, and Esc closes it back to the trigger", async () => {
    const user = userEvent.setup();
    renderWithProviders(<SetupGuide link={link()} />);
    const trigger = screen.getByRole("button", { name: "Open the setup guide" });
    await user.click(trigger);

    const drawer = screen.getByRole("dialog", { name: "Set up read-only access" });
    expect(within(drawer).getByRole("tab", { name: /CloudFormation/ })).toHaveAttribute(
      "aria-selected",
      "true",
    );
    expect(within(drawer).getAllByRole("listitem").length).toBeGreaterThanOrEqual(6);
    expect(drawer).toHaveTextContent(`${policy.count} read-only actions`);
    expect(drawer).toHaveTextContent(link().roleName);
    expect(within(drawer).getByRole("link", { name: /Open AWS CloudFormation/ })).toHaveAttribute(
      "rel",
      "noopener noreferrer",
    );

    await user.keyboard("{Escape}");
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(trigger).toHaveFocus();
  });

  it("manual tab copies the exact template policy and a trust policy for only the scanner role", async () => {
    const user = userEvent.setup();
    renderWithProviders(<SetupGuide link={link()} />);
    await user.click(screen.getByRole("button", { name: "Open the setup guide" }));
    await user.click(screen.getByRole("tab", { name: "Manual in IAM console" }));

    const drawer = screen.getByRole("dialog");
    await user.click(
      within(drawer)
        .getAllByRole("button", { name: /Copy policy JSON/ })
        .at(-1)!,
    );
    expect(await navigator.clipboard.readText()).toBe(permissionsPolicyJson);
    expect(JSON.parse(permissionsPolicyJson)).toEqual(policy.policyDocument);

    await user.click(within(drawer).getByRole("button", { name: "Copy trust policy JSON" }));
    const trust = JSON.parse(await navigator.clipboard.readText());
    expect(trust.Statement).toHaveLength(1);
    expect(trust.Statement[0].Principal).toEqual({ AWS: MOCK_SCANNER_ROLE_ARN });
    expect(trust.Statement[0].Condition.StringEquals["sts:ExternalId"]).toBe(link().externalId);
  });
});
