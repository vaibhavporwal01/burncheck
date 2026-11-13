/**
 * The one money formatter (docs/DESIGN.md 1b). All money is integer USD cents.
 *
 * - Amounts (`/mo` figures, summary tiles): whole dollars at or above $10, cents below.
 * - Balances (credits left, credits total): always cents.
 * - INR: display-only, `cents * rate`, whole rupees with Indian grouping. Label it an estimate.
 */

export type Currency = "USD" | "INR";

export interface FormatMoneyOptions {
  /** Balances always show cents (`$142.18`). Default: false. */
  balance?: boolean;
  /** Append `/mo`. Default: false. */
  perMonth?: boolean;
}

const WHOLE_DOLLAR_THRESHOLD_CENTS = 1000;

const usdWhole = new Intl.NumberFormat("en-US", { maximumFractionDigits: 0 });
const usdCents = new Intl.NumberFormat("en-US", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});
const inrWhole = new Intl.NumberFormat("en-IN", { maximumFractionDigits: 0 });

function assertCents(cents: number): void {
  if (!Number.isSafeInteger(cents)) {
    throw new RangeError(`formatMoney expects integer cents, got ${cents}`);
  }
}

/** Round half away from zero on integers, without float division. */
function roundCentsToDollars(absCents: number): number {
  return Math.floor((absCents + 50) / 100);
}

/**
 * Format integer USD cents for display.
 *
 * @param rate USD -> INR rate. Required for INR, ignored for USD.
 */
export function formatMoney(
  cents: number,
  currency: Currency,
  rate?: number,
  options: FormatMoneyOptions = {},
): string {
  assertCents(cents);
  const { balance = false, perMonth = false } = options;
  const sign = cents < 0 ? "-" : "";
  const abs = Math.abs(cents);
  let body: string;

  if (currency === "INR") {
    if (rate === undefined || !Number.isFinite(rate) || rate <= 0) {
      throw new RangeError("formatMoney: a positive USD->INR rate is required for INR");
    }
    // cents * rate is paise; round once, at the end.
    body = `₹${inrWhole.format(Math.round((abs * rate) / 100))}`;
  } else if (balance) {
    body = `$${usdCents.format(abs / 100)}`;
  } else if (abs === 0) {
    body = "$0";
  } else if (abs >= WHOLE_DOLLAR_THRESHOLD_CENTS) {
    body = `$${usdWhole.format(roundCentsToDollars(abs))}`;
  } else {
    body = `$${usdCents.format(abs / 100)}`;
  }

  return `${sign}${body}${perMonth ? "/mo" : ""}`;
}

/** Sum integer cents. Totals are always computed from cents, never from rounded values. */
export function sumCents(values: readonly number[]): number {
  return values.reduce((total, v) => {
    assertCents(v);
    return total + v;
  }, 0);
}

export const INR_ESTIMATE_LABEL = "Estimate at today's reference rate";
