import { expect, test } from "@playwright/test";
import { gotoApp } from "./helpers";

test.describe("Sign-in and route protection (mock auth)", () => {
  test("signed-out visitors to /app go to /signin and come back after signing in", async ({
    page,
  }) => {
    await page.addInitScript(() => localStorage.setItem("bc-mock-signed-out", "1"));
    await page.goto("/app/inventory");
    await expect(page).toHaveURL(/\/signin\?next=%2Fapp%2Finventory/);
    await page.evaluate(() => localStorage.removeItem("bc-mock-signed-out"));
    await page.getByRole("button", { name: "Continue with Google" }).click();
    await expect(page).toHaveURL(/\/app\/inventory$/);
  });

  test("sign out clears the session and returns to the landing page", async ({ page }) => {
    await gotoApp(page, "/app");
    await page.getByRole("button", { name: "Account menu" }).click();
    await page.getByRole("menuitem", { name: "Sign out" }).click();
    await expect(page).toHaveURL(/\/$/);
    await page.goto("/app");
    await expect(page).toHaveURL(/\/signin/);
  });

  test("an unsafe next= is ignored", async ({ page }) => {
    await page.goto("/signin?next=//evil.example");
    await expect(page).toHaveURL(/\/app$/);
  });
});
