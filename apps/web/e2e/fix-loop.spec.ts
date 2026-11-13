import { expect, test } from "@playwright/test";
import { gotoApp } from "./helpers";

test("fix loop: open a finding from Home, re-check, and see it move to Fixed", async ({ page }) => {
  await gotoApp(page, "/app");
  const burn = page.getByRole("region", { name: "Monthly burn" });
  await expect(burn).toContainText("$148");

  await page.getByRole("link", { name: /NAT gateway running/ }).click();
  await expect(page).toHaveURL(/\/app\/findings\//);
  await expect(page.getByRole("navigation", { name: "Breadcrumb" })).toContainText(
    "NAT gateway running",
  );

  await page.getByRole("button", { name: "I fixed it, re-check" }).click();
  await expect(page.getByText(/Fixed and verified by re-check/)).toBeVisible();
  await expect(page.getByRole("button", { name: "I fixed it, re-check" })).toHaveCount(0);

  await page.getByRole("link", { name: "Home", exact: true }).click();
  await expect(burn).toContainText("$116");
});

test("inventory search from the top bar", async ({ page }) => {
  await gotoApp(page, "/app");
  await page.keyboard.press("/");
  await page.keyboard.type("lambda");
  await page.keyboard.press("Enter");
  await expect(page).toHaveURL(/\/app\/inventory\?q=lambda/);
  await expect(page.getByRole("row", { name: /resize-image/ })).toBeVisible();
  await expect(page.getByRole("row", { name: /eks-workshop-demo/ })).toHaveCount(0);
});
