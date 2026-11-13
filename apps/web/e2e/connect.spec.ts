import { expect, test } from "@playwright/test";
import { gotoApp } from "./helpers";

test("add an account: connect, first scan with live progress, then the report", async ({
  page,
}) => {
  test.setTimeout(90_000);
  await gotoApp(page, "/app");

  await page.getByRole("button", { name: /AWS account: .* Switch account/ }).click();
  await page.getByRole("menuitem", { name: "Add an AWS account" }).click();
  await expect(page).toHaveURL(/\/connect$/);
  await expect(
    page.getByRole("heading", { name: "Give BurnCheck read-only access" }),
  ).toBeVisible();
  await expect(page.getByRole("link", { name: /Open AWS CloudFormation/ })).toHaveAttribute(
    "rel",
    "noopener noreferrer",
  );

  // The mock link connects by itself after a few seconds, then the first scan starts.
  await expect(page).toHaveURL(/\/connect\/scan\?id=[0-9a-f-]{36}$/, { timeout: 20_000 });
  await expect(page.getByText(/Connected to student-project/)).toBeVisible();
  await expect(page.getByRole("heading", { name: "Scanning your account" })).toBeVisible();
  await expect(page.getByRole("list", { name: "Regions" }).getByRole("listitem")).toHaveCount(17);
  await expect(page.getByText(/2 regions couldn.t be scanned; retrying/)).toBeVisible({
    timeout: 30_000,
  });

  const report = page.getByRole("link", { name: /View your report/ });
  await expect(report).toBeVisible({ timeout: 30_000 });
  await report.click();
  await expect(page).toHaveURL(/\/app$/);
});

test("setup guide drawer works from the keyboard", async ({ page }) => {
  await page.goto("/connect");
  const trigger = page.getByRole("button", { name: "Open the setup guide" });
  await trigger.focus();
  await page.keyboard.press("Enter");

  const drawer = page.getByRole("dialog", { name: "Set up read-only access" });
  await expect(drawer).toBeVisible();
  const cfn = drawer.getByRole("tab", { name: /CloudFormation/ });
  await cfn.focus();
  await page.keyboard.press("ArrowRight");
  await expect(drawer.getByRole("tab", { name: "Manual in IAM console" })).toHaveAttribute(
    "aria-selected",
    "true",
  );
  await expect(drawer.getByRole("button", { name: "Copy trust policy JSON" })).toBeVisible();

  // Focus stays inside the drawer.
  for (let i = 0; i < 25; i++) await page.keyboard.press("Tab");
  expect(await drawer.evaluate((d) => d.contains(document.activeElement))).toBe(true);

  await page.keyboard.press("Escape");
  await expect(drawer).toBeHidden();
  await expect(trigger).toBeFocused();
});
