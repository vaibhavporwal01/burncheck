import { expect, type Page } from "@playwright/test";

/** Navigate and wait until the app has hydrated (Quick Ask shortcut listener attached). */
export async function gotoApp(page: Page, path: string) {
  await page.goto(path);
  await expect(page.getByRole("button", { name: /Ask BurnCheck/ })).toHaveAttribute(
    "data-ready",
    "true",
  );
}
