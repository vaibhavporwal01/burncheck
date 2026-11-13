import { expect, test } from "@playwright/test";

test("landing page loads and links into the app", async ({ page }) => {
  await page.goto("/");
  await expect(
    page.getByRole("heading", { level: 1, name: "Find what is burning your AWS credits." }),
  ).toBeVisible();
  await page.getByRole("link", { name: "Sign in" }).click();
  // Mock auth is already signed in, so /signin forwards straight to the app.
  await expect(page).toHaveURL(/\/app$/);
  await expect(page.getByRole("navigation", { name: "Breadcrumb" })).toContainText("Home");
});
