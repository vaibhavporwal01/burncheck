import type { FormatMoneyOptions } from "@/lib/money";
import { isRange, type CentsRange } from "@/lib/cost";
import { cn } from "@/lib/utils";
import { Money } from "./money";

/**
 * A cost that may be a range. Whenever the two ends differ it shows both ("$32.85–$37.35"), never
 * the low end alone, so the numbers on screen add up (DECISIONS, prompt 10a). An exact cost
 * renders exactly like `Money`.
 */
export function MoneyRange({
  cents,
  range,
  className,
  ...options
}: { cents: number; range?: CentsRange; className?: string } & FormatMoneyOptions) {
  if (!isRange(range)) {
    return <Money cents={cents} className={className} {...options} />;
  }
  const { perMonth, ...rest } = options;
  return (
    <span className={cn("inline-flex items-baseline num whitespace-nowrap", className)}>
      <Money cents={range.minCents} {...rest} />
      <span aria-hidden>–</span>
      <span className="sr-only"> to </span>
      <Money cents={range.maxCents} {...rest} perMonth={perMonth} />
    </span>
  );
}
