"use client";

import { Tooltip } from "radix-ui";
import { createContext, useContext, type ReactNode } from "react";
import { formatMoney, INR_ESTIMATE_LABEL, type FormatMoneyOptions } from "@/lib/money";
import { useCurrency } from "@/lib/stores/currency";
import { cn } from "@/lib/utils";

/** Cached daily USD->INR rate (GET /fx/usd-inr). Null until loaded. */
const FxRateContext = createContext<number | null>(null);

export function FxRateProvider({ rate, children }: { rate: number | null; children: ReactNode }) {
  return <FxRateContext.Provider value={rate}>{children}</FxRateContext.Provider>;
}

export function useFxRate(): number | null {
  return useContext(FxRateContext);
}

/**
 * Renders integer USD cents in the user's display currency (Geist Mono, tabular-nums).
 * USD amounts show the INR estimate on hover; INR amounts show the USD figure and the
 * "estimate" label. Falls back to USD while the rate is unknown.
 */
export function Money({
  cents,
  className,
  ...options
}: { cents: number; className?: string } & FormatMoneyOptions) {
  const currency = useCurrency();
  const rate = useFxRate();
  const usd = formatMoney(cents, "USD", undefined, options);

  if (rate === null) {
    return <span className={cn("num", className)}>{usd}</span>;
  }

  const inr = formatMoney(cents, "INR", rate, options);
  const shown = currency === "INR" ? inr : usd;
  const tip = currency === "INR" ? `${usd} · ${INR_ESTIMATE_LABEL}` : `≈ ${inr} (estimate)`;

  return (
    <Tooltip.Root delayDuration={300}>
      <Tooltip.Trigger asChild>
        <span tabIndex={0} className={cn("num", className)}>
          {shown}
        </span>
      </Tooltip.Trigger>
      <Tooltip.Portal>
        <Tooltip.Content
          sideOffset={6}
          className="z-50 rounded-badge border border-subtle bg-raised px-2 py-1 text-label-s text-secondary shadow-float"
        >
          <span className="num">{tip}</span>
        </Tooltip.Content>
      </Tooltip.Portal>
    </Tooltip.Root>
  );
}
