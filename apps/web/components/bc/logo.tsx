import Image from "next/image";
import { cn } from "@/lib/utils";

/**
 * The terminal-tile mark from brand/mark.svg (copied to public/). The tile stays navy in
 * light mode because it is an app icon (DESIGN.md 1a). Figma 3:156.
 */
export function Mark({ size = 28, className }: { size?: number; className?: string }) {
  return (
    <Image
      src="/mark.svg"
      width={size}
      height={size}
      alt=""
      aria-hidden
      unoptimized
      priority
      className={cn("shrink-0", className)}
    />
  );
}

/** Mark + `~/burncheck` wordmark in Geist Mono Medium. Figma 3:152. */
export function Logo({ className }: { className?: string }) {
  return (
    <span className={cn("inline-flex items-center gap-2.5", className)}>
      <Mark size={28} />
      <span className="font-mono text-[17px] leading-6 font-medium tracking-[-0.02em] text-primary">
        <span className="text-tertiary">~/</span>burncheck
      </span>
      <span className="sr-only">BurnCheck</span>
    </span>
  );
}
