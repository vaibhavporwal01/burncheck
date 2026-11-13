import { describe, expect, it } from "vitest";
import { formatMoney, sumCents } from "./money";

describe("formatMoney (DESIGN.md 1b cases)", () => {
  it.each([
    [14833, "USD", undefined, {}, "$148"],
    [845, "USD", undefined, {}, "$8.45"],
    [14218, "USD", undefined, { balance: true }, "$142.18"],
    [14833, "INR", 84, {}, "₹12,460"],
    [148333, "INR", 84, {}, "₹1,24,600"],
    [0, "USD", undefined, {}, "$0"],
    [48, "USD", undefined, {}, "$0.48"],
  ] as const)("(%i, %s, %s, %o) -> %s", (cents, currency, rate, opts, expected) => {
    expect(formatMoney(cents, currency, rate, opts)).toBe(expected);
  });
});

describe("formatMoney edges", () => {
  it("switches to whole dollars at exactly $10", () => {
    expect(formatMoney(999, "USD")).toBe("$9.99");
    expect(formatMoney(1000, "USD")).toBe("$10");
  });

  it("rounds half up to whole dollars", () => {
    expect(formatMoney(14850, "USD")).toBe("$149");
    expect(formatMoney(14849, "USD")).toBe("$148");
  });

  it("groups thousands in USD", () => {
    expect(formatMoney(12345678, "USD")).toBe("$123,457");
    expect(formatMoney(12345678, "USD", undefined, { balance: true })).toBe("$123,456.78");
  });

  it("shows a zero balance with cents", () => {
    expect(formatMoney(0, "USD", undefined, { balance: true })).toBe("$0.00");
  });

  it("appends /mo", () => {
    expect(formatMoney(3300, "USD", undefined, { perMonth: true })).toBe("$33/mo");
    expect(formatMoney(3300, "INR", 84, { perMonth: true })).toBe("₹2,772/mo");
  });

  it("keeps the sign for negative amounts", () => {
    expect(formatMoney(-845, "USD")).toBe("-$8.45");
  });

  it("requires a rate for INR", () => {
    expect(() => formatMoney(100, "INR")).toThrow(RangeError);
    expect(() => formatMoney(100, "INR", 0)).toThrow(RangeError);
  });

  it("rejects non-integer cents", () => {
    expect(() => formatMoney(1.5, "USD")).toThrow(RangeError);
  });
});

describe("sumCents", () => {
  it("sums exactly where floats would drift", () => {
    expect(sumCents([10, 20])).toBe(30);
    expect(formatMoney(sumCents([1483, 1483, 1483]), "USD")).toBe("$44");
  });
});
