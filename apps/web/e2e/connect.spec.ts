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
