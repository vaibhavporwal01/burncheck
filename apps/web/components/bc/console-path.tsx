"use client";

import { Copy } from "lucide-react";
import { copyText } from "@/lib/clipboard";
import { cn } from "@/lib/utils";

/** Mono "Service › Page › Action" chip with a copy button (finding fixes, setup guide). */
export function ConsolePath({ path, className }: { path: string; className?: string }) {
  return (
    <span className={cn("flex items-center gap-1.5 self-start", className)}>
      <span className="rounded-badge border border-subtle bg-inset px-2 py-0.5 num text-mono-s text-secondary">
        {path}
      </span>
      <button
        type="button"
        aria-label={`Copy console path: ${path}`}
        onClick={() => void copyText(path, "Console path")}
        className="cursor-pointer rounded-badge p-1 text-tertiary hover:bg-raised hover:text-primary"
      >
        <Copy aria-hidden size={12} strokeWidth={1.75} />
      </button>
    </span>
  );
}
