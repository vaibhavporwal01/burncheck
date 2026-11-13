import { AlertTriangle, RotateCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api/client";
import { cn } from "@/lib/utils";

/** Error block with a retry. 404s read as "not found" (the API hides other users' data). */
export function ErrorState({
  error,
  onRetry,
  what = "this",
  className,
}: {
  error: unknown;
  onRetry?: () => void;
  what?: string;
  className?: string;
}) {
  const notFound = error instanceof ApiError && error.status === 404;
  return (
    <div
      role="alert"
      className={cn(
        "flex flex-col items-center gap-3 rounded-card border border-subtle bg-surface px-6 py-10 text-center",
        className,
      )}
    >
      <span className="flex size-10 items-center justify-center rounded-card bg-red-soft text-red-text">
        <AlertTriangle aria-hidden size={20} strokeWidth={1.75} />
      </span>
      <p className="text-heading-s text-primary">
        {notFound ? `We couldn't find ${what}` : `Couldn't load ${what}`}
      </p>
      <p className="max-w-sm text-body-s text-secondary">
        {notFound
          ? "It may have been removed, or it belongs to a different account."
          : "Check your connection and try again."}
      </p>
      {onRetry && !notFound ? (
        <Button variant="secondary" onClick={onRetry}>
          <RotateCw aria-hidden strokeWidth={1.75} />
          Try again
        </Button>
      ) : null}
    </div>
  );
}

/** Pulsing placeholder block. */
export function Skeleton({ className }: { className?: string }) {
  return (
    <span aria-hidden className={cn("block animate-pulse rounded-badge bg-raised", className)} />
  );
}

/** Screen-reader announcement + visual skeleton wrapper. */
export function Loading({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div role="status" aria-label={label} aria-busy="true" className="contents">
      {children}
    </div>
  );
}
