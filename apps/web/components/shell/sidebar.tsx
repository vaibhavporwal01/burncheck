"use client";

import { useQueryClient } from "@tanstack/react-query";
import {
  ChevronDown,
  LogOut,
  Monitor,
  Moon,
  MoreHorizontal,
  Plus,
  Settings,
  Sun,
} from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useTheme } from "next-themes";
import { useSyncExternalStore } from "react";
import { Logo } from "@/components/bc/logo";
import { NavItem } from "@/components/bc/nav-item";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuRadioGroup,
  DropdownMenuRadioItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { formatMoney } from "@/lib/money";
import { useMe, useRunway } from "@/lib/api/hooks";
import { signOut, useAuth } from "@/lib/auth/store";
import { useQuickAskStore } from "@/lib/stores/quick-ask";
import { ANONYMOUS_USER, useCurrencyStore } from "@/lib/stores/currency";
import { maskAccountId } from "@/lib/format";
import { fromHighEnd, RUNWAY_TONE, runwayPercent } from "@/lib/runway";
import { cn } from "@/lib/utils";
import { ACCOUNT_NAV, isActive, MAIN_NAV } from "./nav";

function initials(name: string | null | undefined): string {
  if (!name) return "?";
  return name
    .split(/\s+/)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() ?? "")
    .join("");
}

function AccountSwitcher() {
  const { data: me } = useMe();
  const links = me?.links ?? [];
  const active = links.find((l) => l.id === me?.activeLinkId) ?? links[0];
  const alias = active?.accountAlias ?? (me ? "No account" : "Loading…");

  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        aria-label={`AWS account: ${alias}. Switch account`}
        className="flex w-full cursor-pointer items-center gap-2.5 rounded-button border border-subtle bg-inset px-2.5 py-2 text-left hover:border-strong"
      >
        <span className="flex size-[26px] shrink-0 items-center justify-center rounded-[7px] bg-ember-soft text-label-s text-ember-text">
          {alias[0]?.toUpperCase()}
        </span>
        <span className="flex min-w-0 flex-1 flex-col">
          <span className="truncate text-label-m text-primary">{alias}</span>
          <span className="num text-mono-s text-tertiary">
            {maskAccountId(active?.accountId ?? null)}
          </span>
        </span>
        <ChevronDown aria-hidden size={14} strokeWidth={1.75} className="text-tertiary" />
      </DropdownMenuTrigger>
      <DropdownMenuContent align="start" className="w-[224px]">
        <DropdownMenuLabel>AWS accounts ({links.length} of 3)</DropdownMenuLabel>
        {links.map((l) => (
          <DropdownMenuItem key={l.id}>
            <span className="flex-1 truncate">{l.accountAlias ?? "Pending"}</span>
            <span className="num text-mono-s text-tertiary">{maskAccountId(l.accountId)}</span>
          </DropdownMenuItem>
        ))}
        <DropdownMenuSeparator />
        <DropdownMenuItem disabled={links.length >= 3} asChild>
          <Link href="/connect">
            <Plus aria-hidden strokeWidth={1.75} />
            Add an AWS account
          </Link>
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

/**
 * Sidebar credits runway card. Amber at 14 days or fewer, red at 7 (SPEC "States to design"). Says
 * when the date comes from the high end of a ranged burn.
 */
function RunwayCard() {
  const { data: r, isError } = useRunway();
  if (!r) {
    return (
      <div className="flex h-[78px] flex-col justify-center rounded-button-l border border-subtle bg-inset p-3 text-label-s text-tertiary">
        {isError ? (
          "Runway unavailable"
        ) : (
          <span className="h-3 w-24 animate-pulse rounded-badge bg-raised" />
        )}
      </div>
    );
  }
  const tone = RUNWAY_TONE[r.status];
  const pct = runwayPercent(r);

  return (
    <Link
      href="/app/history"
      className="flex flex-col gap-2 rounded-button-l border border-subtle bg-inset p-3 hover:border-strong"
    >
      <span className="flex items-start justify-between text-label-s">
        <span className="text-secondary">Credits runway</span>
        <span className={cn("num text-mono-s", tone.text)}>
          {r.daysLeft === null ? "no end date" : `${r.daysLeft} days`}
        </span>
      </span>
      <span
        role="meter"
        aria-label="Credits remaining"
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={pct}
        className="h-1 w-full overflow-hidden rounded-pill bg-raised"
      >
        <span className={cn("block h-1 rounded-pill", tone.bar)} style={{ width: `${pct}%` }} />
      </span>
      <span className="num text-mono-s text-tertiary">
        {formatMoney(r.creditsRemainingCents, "USD", undefined, { balance: true })} of{" "}
        {formatMoney(r.creditsTotalCents, "USD", undefined, { balance: true })} left
      </span>
      {fromHighEnd(r) ? (
        <span className="text-label-s text-tertiary">Based on high-end burn</span>
      ) : null}
    </Link>
  );
}

const subscribeNoop = () => () => {};

/** Account menu at the bottom of the sidebar. Holds the theme toggle (DESIGN.md 4). */
function AccountMenu() {
  const { theme, setTheme } = useTheme();
  // next-themes only knows the theme on the client; avoid a hydration mismatch.
  const mounted = useSyncExternalStore(
    subscribeNoop,
    () => true,
    () => false,
  );
  const { data: me } = useMe();
  const user = useAuth((s) => s.user);
  const router = useRouter();
  const queryClient = useQueryClient();
  // The signed-in Google identity, falling back to the API's profile.
  const displayName = user?.displayName ?? me?.displayName ?? null;
  const name = displayName ?? user?.email ?? me?.email ?? "";

  async function onSignOut() {
    await signOut();
    // Nothing from this user may linger in the browser after sign-out.
    queryClient.clear();
    useQuickAskStore.getState().reset();
    useQuickAskStore.getState().setOpen(false);
    useCurrencyStore.getState().setUser(ANONYMOUS_USER);
    router.replace("/");
  }

  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        aria-label="Account menu"
        className="flex w-full cursor-pointer items-center gap-2.5 rounded-button px-1.5 py-1 text-left hover:bg-raised"
      >
        {user?.photoURL ? (
          // Google profile photo (allowed by the CSP img-src); no referrer sent.
          // eslint-disable-next-line @next/next/no-img-element
          <img
            src={user.photoURL}
            alt=""
            width={26}
            height={26}
            referrerPolicy="no-referrer"
            className="size-[26px] shrink-0 rounded-pill border border-strong"
          />
        ) : (
          <span className="flex size-[26px] shrink-0 items-center justify-center rounded-pill border border-strong bg-raised text-label-s text-secondary">
            {initials(displayName)}
          </span>
        )}
        <span className="flex-1 truncate text-label-m text-primary">{name}</span>
        <MoreHorizontal aria-hidden size={16} strokeWidth={1.75} className="text-tertiary" />
      </DropdownMenuTrigger>
      <DropdownMenuContent side="top" align="start" className="w-[224px]">
        <DropdownMenuLabel>Theme</DropdownMenuLabel>
        <DropdownMenuRadioGroup value={mounted ? theme : undefined} onValueChange={setTheme}>
          <DropdownMenuRadioItem value="dark">
            <Moon aria-hidden strokeWidth={1.75} />
            Dark
          </DropdownMenuRadioItem>
          <DropdownMenuRadioItem value="light">
            <Sun aria-hidden strokeWidth={1.75} />
            Light
          </DropdownMenuRadioItem>
          <DropdownMenuRadioItem value="system">
            <Monitor aria-hidden strokeWidth={1.75} />
            System
          </DropdownMenuRadioItem>
        </DropdownMenuRadioGroup>
        <DropdownMenuSeparator />
        <DropdownMenuItem asChild>
          <Link href="/app/settings">
            <Settings aria-hidden strokeWidth={1.75} />
            Settings
          </Link>
        </DropdownMenuItem>
        <DropdownMenuItem onSelect={() => void onSignOut()}>
          <LogOut aria-hidden strokeWidth={1.75} />
          Sign out
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

export function Sidebar() {
  const pathname = usePathname();
  const { data: me } = useMe();
  const accountNav = ACCOUNT_NAV.filter((n) => !n.adminOnly || me?.isAdmin);

  return (
    <aside
      aria-label="Sidebar"
      className="sticky top-0 flex h-screen w-[248px] shrink-0 flex-col justify-between border-r border-subtle bg-surface px-3 pt-4 pb-3.5"
    >
      <div className="flex flex-col gap-[18px]">
        <Link
          href="/app"
          className="self-start rounded-button px-1.5 py-1"
          aria-label="BurnCheck home"
        >
          <Logo />
        </Link>
        <AccountSwitcher />
        <nav aria-label="Main" className="flex flex-col gap-0.5">
          {MAIN_NAV.map((n) => (
            <NavItem
              key={n.href}
              href={n.href}
              icon={n.icon}
              label={n.label}
              active={isActive(n.href, pathname)}
            />
          ))}
        </nav>
        <nav aria-labelledby="nav-account" className="flex flex-col gap-0.5">
          <h2 id="nav-account" className="px-2.5 py-1 text-overline text-tertiary uppercase">
            Account
          </h2>
          {accountNav.map((n) => (
            <NavItem
              key={n.href}
              href={n.href}
              icon={n.icon}
              label={n.label}
              active={isActive(n.href, pathname)}
            />
          ))}
        </nav>
      </div>
      <div className="flex flex-col gap-3">
        <RunwayCard />
        <AccountMenu />
      </div>
    </aside>
  );
}
