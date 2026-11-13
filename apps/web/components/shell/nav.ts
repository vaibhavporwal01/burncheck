import {
  Activity,
  House,
  Layers,
  Map,
  MessageSquare,
  Shield,
  SlidersHorizontal,
  type LucideIcon,
} from "lucide-react";

export interface NavEntry {
  href: string;
  label: string;
  icon: LucideIcon;
  /** Only shown to admins (UI hint; the server enforces it). */
  adminOnly?: boolean;
}

/** DESIGN.md 4: Home, Inventory, Plan, Ask, History; then Account: Settings, Admin. */
export const MAIN_NAV: NavEntry[] = [
  { href: "/app", label: "Home", icon: House },
  { href: "/app/inventory", label: "Inventory", icon: Layers },
  { href: "/app/plan", label: "Plan", icon: Map },
  { href: "/app/ask", label: "Ask", icon: MessageSquare },
  { href: "/app/history", label: "History", icon: Activity },
];

export const ACCOUNT_NAV: NavEntry[] = [
  { href: "/app/settings", label: "Settings", icon: SlidersHorizontal },
  { href: "/admin", label: "Admin", icon: Shield, adminOnly: true },
];

const EXTRA_TITLES: [RegExp, string][] = [
  [/^\/app\/findings\//, "Finding"],
  [/^\/app\/teardown/, "Teardown check"],
  [/^\/app\/act-now/, "Act now"],
];

export function isActive(href: string, pathname: string): boolean {
  if (href === "/app") return pathname === "/app" || pathname.startsWith("/app/findings/");
  return pathname === href || pathname.startsWith(`${href}/`);
}

/** Page title for the breadcrumb. */
export function titleForPath(pathname: string): string {
  for (const [re, title] of EXTRA_TITLES) if (re.test(pathname)) return title;
  const entry = [...MAIN_NAV, ...ACCOUNT_NAV]
    .filter((n) => n.href !== "/app")
    .find((n) => isActive(n.href, pathname));
  return entry?.label ?? "Home";
}
