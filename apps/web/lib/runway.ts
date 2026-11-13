import type { Schemas } from "@/lib/api/client";

/** Runway colours: amber under 14 days, red under 7 (SPEC "States to design"). */
export const RUNWAY_TONE: Record<Schemas["Runway"]["status"], { text: string; bar: string }> = {
  ok: { text: "text-blue-text", bar: "bg-blue" },
  warning: { text: "text-amber-text", bar: "bg-amber" },
  critical: { text: "text-red-text", bar: "bg-red" },
};

/** Remaining credits as a whole percentage of the total (integer math). */
export function runwayPercent(
  r: Pick<Schemas["Runway"], "creditsRemainingCents" | "creditsTotalCents">,
) {
  if (r.creditsTotalCents <= 0) return 0;
  return Math.min(100, Math.round((r.creditsRemainingCents * 100) / r.creditsTotalCents));
}
