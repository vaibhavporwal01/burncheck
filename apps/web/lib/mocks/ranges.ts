import { costRange, isRange, sumRanges, type CentsRange, type Costed } from "@/lib/cost";

/** The total of some costed items as a range (low end is the point value). */
export function totalOf(items: Costed[]): CentsRange {
  return sumRanges(items.map(costRange));
}

/**
 * `{ [name]: range }` only when the two ends differ, so mocks match the contract: a range field is
 * present exactly when some cost is a range.
 */
export function rangeField<K extends string>(
  name: K,
  range: CentsRange,
): Partial<Record<K, CentsRange>> {
  return isRange(range) ? ({ [name]: range } as Record<K, CentsRange>) : {};
}

/** NAT gateway in us-east-1: $0.045/h all month, plus 0 to 100 GB at $0.045/GB (Estimates). */
export const NAT_RANGE: CentsRange = { minCents: 3285, maxCents: 3735 };
