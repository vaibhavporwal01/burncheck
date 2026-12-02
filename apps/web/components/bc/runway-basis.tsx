import type { Schemas } from "@/lib/api/client";
import { fromHighEnd } from "@/lib/runway";
import { cn } from "@/lib/utils";
import { Money } from "./money";

/** "Based on the high end of your burn": shown only when some cost is a range. */
export function RunwayBasis({
  runway,
  className,
}: {
  runway: Pick<Schemas["Runway"], "burnBasis" | "dailyBurnCents">;
  className?: string;
}) {
  if (!fromHighEnd(runway)) return null;
  return (
    <p className={cn("text-label-s text-tertiary", className)}>
      Based on the high end of your burn (<Money cents={runway.dailyBurnCents} />
      /day)
    </p>
  );
}
