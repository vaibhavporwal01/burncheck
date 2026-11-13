import { expect, test } from "@playwright/test";
import { gotoApp } from "./helpers";

test.describe("Quick Ask shortcut", () => {
  test("Ctrl+J opens the panel from anywhere, Esc closes it and focus returns", async ({
    page,
  }) => {
    await gotoApp(page, "/app/inventory");
    const launcher = page.getByRole("button", { name: /Ask BurnCheck/ });
    await expect(launcher).toBeVisible();

    // Works even while typing in another input.
    await page.getByRole("searchbox", { name: "Search resources" }).click();
    await page.keyboard.press("Control+j");
    const panel = page.getByRole("dialog", { name: "Ask BurnCheck" });
    await expect(panel).toBeVisible();
    await expect(panel.getByTestId("quick-ask-context")).toContainText("Sees: Inventory");
    await expect(panel.getByRole("textbox", { name: "Message" })).toBeFocused();

    await page.keyboard.press("Escape");
    await expect(panel).toBeHidden();
    await expect(launcher).toBeFocused();
  });

  test("Meta+J toggles the panel, and a question gets a full answer after thinking", async ({
    page,
  }) => {
    await gotoApp(page, "/app");
    await page.keyboard.press("Meta+j");
    const panel = page.getByRole("dialog", { name: "Ask BurnCheck" });
    await expect(panel).toBeVisible();

    await panel.getByRole("textbox", { name: "Message" }).fill("What should I fix first?");
    await page.keyboard.press("Enter");
    await expect(panel.getByRole("status")).toContainText("Thinking");
    await expect(panel.getByText(/Start with the exposed access key/)).toBeVisible();
    await expect(panel.getByRole("status")).toBeHidden();

    await page.keyboard.press("Meta+j");
    await expect(panel).toBeHidden();
  });

  test("focus stays trapped inside the open panel", async ({ page }) => {
    await gotoApp(page, "/app");
    await page.keyboard.press("Control+j");
    const panel = page.getByRole("dialog", { name: "Ask BurnCheck" });
    await expect(panel).toBeVisible();
    for (let i = 0; i < 12; i++) {
      await page.keyboard.press("Tab");
      const inside = await panel.evaluate((el) => el.contains(document.activeElement));
      expect(inside).toBe(true);
    }
  });

  test("no launcher on the full Ask page; Open full chat keeps the conversation route", async ({
    page,
  }) => {
    await gotoApp(page, "/app");
    await page.keyboard.press("Control+j");
    await page.getByRole("link", { name: "Open full chat" }).click();
    await expect(page).toHaveURL(/\/app\/ask$/);
    await expect(page.getByRole("button", { name: /Ask BurnCheck/ })).toHaveCount(0);
    await expect(page.getByRole("dialog")).toHaveCount(0);
  });
});
