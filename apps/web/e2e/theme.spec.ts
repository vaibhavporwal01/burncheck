import { expect, test } from "@playwright/test";
import { gotoApp } from "./helpers";

test.describe("Theme toggle", () => {
  test("defaults to dark, switches to light from the account menu, and persists", async ({
    page,
  }) => {
    await page.emulateMedia({ colorScheme: "light" });
    await gotoApp(page, "/app");
    const html = page.locator("html");
    await expect(html).toHaveClass(/\bdark\b/);

    await page.getByRole("button", { name: "Account menu" }).click();
    await page.getByRole("menuitemradio", { name: "Light" }).click();
    await expect(html).toHaveClass(/\blight\b/);
    await expect(html).not.toHaveClass(/\bdark\b/);
    const canvas = await page.evaluate(() =>
      getComputedStyle(document.body).getPropertyValue("background-color"),
    );
    expect(canvas).toBe("rgb(244, 245, 247)");

    await page.reload();
    await expect(html).toHaveClass(/\blight\b/);

    await page.getByRole("button", { name: "Account menu" }).click();
    await expect(page.getByRole("menuitemradio", { name: "Light" })).toHaveAttribute(
      "aria-checked",
      "true",
    );
    await page.getByRole("menuitemradio", { name: "Dark" }).click();
    await expect(html).toHaveClass(/\bdark\b/);
  });

  test("System follows the OS preference", async ({ page }) => {
    await page.emulateMedia({ colorScheme: "light" });
    await gotoApp(page, "/app");
    await page.getByRole("button", { name: "Account menu" }).click();
    await page.getByRole("menuitemradio", { name: "System" }).click();
    await expect(page.locator("html")).toHaveClass(/\blight\b/);
    await page.emulateMedia({ colorScheme: "dark" });
    await expect(page.locator("html")).toHaveClass(/\bdark\b/);
  });
});
