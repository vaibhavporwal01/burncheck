import { cn } from "@/lib/utils";

export type BadgeSeverity = "critical" | "high" | "medium" | "low" | "fixed";

const STYLES: Record<BadgeSeverity, { label: string; box: string; dot: string }> = {
  critical: { label: "Critical", box: "bg-red-soft text-red-text", dot: "bg-red" },
  high: { label: "High", box: "bg-ember-soft text-ember-text", dot: "bg-ember" },
  medium: { label: "Medium", box: "bg-amber-soft text-amber-text", dot: "bg-amber" },
  low: { label: "Low", box: "bg-blue-soft text-blue-text", dot: "bg-blue" },
  fixed: { label: "Fixed", box: "bg-mint-soft text-mint-text", dot: "bg-mint" },
};

/** Figma 3:201 to 3:217. Colour carries meaning, so the label is always shown too. */
export function SeverityBadge({
  severity,
  className,
}: {
  severity: BadgeSeverity;
  className?: string;
}) {
  const s = STYLES[severity];
  return (
    <span
      data-severity={severity}
      className={cn(
        "inline-flex items-center gap-1.5 rounded-badge py-[3px] pr-2 pl-[7px] text-label-s whitespace-nowrap",
        s.box,
        className,
      )}
    >
      <span aria-hidden className={cn("size-1.5 rounded-full", s.dot)} />
      {s.label}
    </span>
  );
}
