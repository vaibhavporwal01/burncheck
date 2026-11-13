import type { ReactNode } from "react";

export function PageHeader({
  title,
  description,
  actions,
}: {
  title: ReactNode;
  description?: ReactNode;
  actions?: ReactNode;
}) {
  return (
    <div className="flex items-end justify-between gap-6">
      <div className="flex min-w-0 flex-col gap-1">
        <h1 className="text-heading-l text-primary">{title}</h1>
        {description ? <p className="text-body-m text-secondary">{description}</p> : null}
      </div>
      {actions ? <div className="flex shrink-0 items-end gap-2">{actions}</div> : null}
    </div>
  );
}
