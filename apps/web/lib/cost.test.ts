import { describe, expect, it } from "vitest";
import { costRange, isRange, sumRanges } from "./cost";

describe("cost ranges", () => {
  it("treats an exact cost as a range of one number", () => {
    expect(costRange({ estimatedMonthlyCents: 818 })).toEqual({ minCents: 818, maxCents: 818 });
    expect(
      costRange({
        estimatedMonthlyCents: 3285,
        estimatedMonthlyRange: { minCents: 3285, maxCents: 3735 },
      }),
    ).toEqual({ minCents: 3285, maxCents: 3735 });
  });

  it("adds both ends in integer cents", () => {
    expect(
      sumRanges([
        { minCents: 818, maxCents: 818 },
        { minCents: 3285, maxCents: 3735 },
      ]),
    ).toEqual({ minCents: 4103, maxCents: 4553 });
    expect(sumRanges([])).toEqual({ minCents: 0, maxCents: 0 });
  });

  it("is a range only when the ends differ", () => {
    expect(isRange(undefined)).toBe(false);
    expect(isRange({ minCents: 5, maxCents: 5 })).toBe(false);
    expect(isRange({ minCents: 5, maxCents: 6 })).toBe(true);
  });
});
