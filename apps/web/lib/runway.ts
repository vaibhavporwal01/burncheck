import type { Schemas } from "@/lib/api/client";

/** Runway colours: amber at 14 days or fewer, red at 7 or fewer (SPEC "States to design"). */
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

/**
 * True when the run-out date is projected from the high end of a ranged burn. Clients then label
 * the runway so it reconciles with the burn range shown elsewhere (DECISIONS, prompt 10a).
 */
export function fromHighEnd(r: Pick<Schemas["Runway"], "burnBasis">) {
  return r.burnBasis === "rangeHigh";
}
