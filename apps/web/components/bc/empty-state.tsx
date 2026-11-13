import type { LucideIcon } from "lucide-react";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

export function EmptyState({
  icon: Icon,
  title,
  description,
  action,
  className,
}: {
  icon: LucideIcon;
  title: string;
  description?: ReactNode;
  action?: ReactNode;
  className?: string;
}) {
  return (
    <div
      className={cn(
        "flex flex-col items-center gap-3 rounded-card border border-dashed border-subtle px-6 py-10 text-center",
        className,
      )}
    >
      <span className="flex size-10 items-center justify-center rounded-card bg-inset text-tertiary">
        <Icon aria-hidden size={20} strokeWidth={1.75} />
      </span>
      <div className="flex flex-col gap-1">
        <p className="text-heading-s text-primary">{title}</p>
        {description ? <p className="max-w-sm text-body-s text-secondary">{description}</p> : null}
      </div>
      {action}
    </div>
  );
}
