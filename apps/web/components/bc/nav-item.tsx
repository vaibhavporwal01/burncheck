import type { LucideIcon } from "lucide-react";
import Link from "next/link";
import { cn } from "@/lib/utils";

/** Sidebar nav item, Figma 3:225 (default) and 3:230 (active). */
export function NavItem({
  href,
  icon: Icon,
  label,
  active = false,
  className,
}: {
  href: string;
  icon: LucideIcon;
  label: string;
  active?: boolean;
  className?: string;
}) {
  return (
    <Link
      href={href}
      aria-current={active ? "page" : undefined}
      className={cn(
        "flex w-full items-center gap-2.5 rounded-button border px-2.5 py-[7px] text-label-m transition-colors",
        active
          ? "border-subtle bg-raised text-primary"
          : "border-transparent text-secondary hover:bg-raised hover:text-primary",
        className,
      )}
    >
      <Icon
        aria-hidden
        size={20}
        strokeWidth={1.75}
        className={active ? "text-ember" : "text-tertiary"}
      />
      {label}
    </Link>
  );
}
