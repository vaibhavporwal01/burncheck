import type { LucideIcon } from "lucide-react";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

export type StatTone = "default" | "ember" | "mint" | "amber" | "red";

const TONE: Record<StatTone, string> = {
  default: "text-primary",
  ember: "text-ember-text",
  mint: "text-mint-text",
  amber: "text-amber-text",
  red: "text-red-text",
};

/** Summary tile: overline label, big mono value, one line of context. */
export function StatCard({
  label,
  value,
  hint,
  icon: Icon,
  tone = "default",
  className,
}: {
  label: string;
  value: ReactNode;
  hint?: ReactNode;
  icon?: LucideIcon;
  tone?: StatTone;
  className?: string;
}) {
  return (
    <section
      aria-label={label}
      className={cn(
        "flex flex-col gap-2 rounded-card border border-subtle bg-surface p-5",
        className,
      )}
    >
      <div className="flex items-center justify-between gap-2">
        <h3 className="text-overline text-tertiary uppercase">{label}</h3>
        {Icon ? <Icon aria-hidden size={16} strokeWidth={1.75} className="text-tertiary" /> : null}
      </div>
      <div className={cn("num text-mono-l", TONE[tone])}>{value}</div>
      {hint ? <div className="text-body-s text-secondary">{hint}</div> : null}
    </section>
  );
}
