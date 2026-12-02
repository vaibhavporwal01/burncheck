import type { Schemas } from "@/lib/api/client";

export type CentsRange = Schemas["CentsRange"];

/** Anything with an estimated monthly cost: findings, resources, teardown items. */
export interface Costed {
  estimatedMonthlyCents: number;
  estimatedMonthlyRange?: CentsRange;
}

/**
 * The cost of one item as a range. An exact cost is a range of one number. The point value is
 * always the low end (the API sends `estimatedMonthlyCents = minCents`).
 */
export function costRange(item: Costed): CentsRange {
  return (
    item.estimatedMonthlyRange ?? {
      minCents: item.estimatedMonthlyCents,
      maxCents: item.estimatedMonthlyCents,
    }
  );
}

/** Adds ranges end to end, in integer cents. */
export function sumRanges(ranges: CentsRange[]): CentsRange {
  return ranges.reduce(
    (t, r) => ({ minCents: t.minCents + r.minCents, maxCents: t.maxCents + r.maxCents }),
    { minCents: 0, maxCents: 0 },
  );
}

/** True when the two ends differ, so the UI must show both (DECISIONS, prompt 10a). */
export function isRange(range: CentsRange | undefined): range is CentsRange {
  return range !== undefined && range.minCents !== range.maxCents;
}
