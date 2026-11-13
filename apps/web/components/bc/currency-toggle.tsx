"use client";

import type { Currency } from "@/lib/money";
import { useCurrency, useCurrencyStore } from "@/lib/stores/currency";
import { cn } from "@/lib/utils";

const OPTIONS: { value: Currency; label: string; name: string }[] = [
  { value: "USD", label: "$ USD", name: "US dollars" },
  { value: "INR", label: "₹ INR", name: "Indian rupees (estimate)" },
];

/** USD | INR display switch, Figma component set 27:36. */
export function CurrencyToggle({
  className,
  onChange,
}: {
  className?: string;
  /** Called after the local choice changes (e.g. to sync Settings to the server). */
  onChange?: (currency: Currency) => void;
}) {
  const currency = useCurrency();
  const setCurrency = useCurrencyStore((s) => s.setCurrency);

  return (
    <div
      role="radiogroup"
      aria-label="Display currency"
      className={cn(
        "inline-flex items-start gap-0.5 rounded-button border border-subtle bg-inset p-0.5",
        className,
      )}
    >
      {OPTIONS.map((o) => {
        const selected = o.value === currency;
        return (
          <button
            key={o.value}
            type="button"
            role="radio"
            aria-checked={selected}
            aria-label={o.name}
            onClick={() => {
              setCurrency(o.value);
              onChange?.(o.value);
            }}
            className={cn(
              "cursor-pointer rounded-badge border px-2.5 py-[4px] font-mono text-label-s whitespace-nowrap transition-colors",
              selected
                ? "border-strong bg-raised text-primary"
                : "border-transparent text-tertiary hover:text-secondary",
            )}
          >
            {o.label}
          </button>
        );
      })}
    </div>
  );
}
