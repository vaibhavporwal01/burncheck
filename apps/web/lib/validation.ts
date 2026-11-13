import { z } from "@/lib/zod";

/** "Mark as expected" (snooze) form. Mirrors SnoozeRequest in api/openapi.yaml. */
export const snoozeSchema = z
  .object({
    reason: z
      .string()
      .trim()
      .min(1, "Tell us why this is expected.")
      .max(200, "Keep the reason under 200 characters."),
  })
  .strict();

/** "Report a wrong finding" form. Mirrors WrongFindingReportRequest. */
export const wrongReportSchema = z
  .object({
    note: z
      .string()
      .trim()
      .max(1000, "Keep the note under 1000 characters.")
      .transform((v) => (v === "" ? undefined : v))
      .optional(),
    includeResourceName: z.boolean(),
  })
  .strict();

/** Only follow console links to the AWS console over HTTPS (defence in depth). */
export function safeConsoleUrl(url: string | null | undefined): string | null {
  if (!url) return null;
  try {
    const u = new URL(url);
    return u.protocol === "https:" &&
      (u.hostname === "console.aws.amazon.com" || u.hostname.endsWith(".console.aws.amazon.com"))
      ? u.toString()
      : null;
  } catch {
    return null;
  }
}
