"use client";

import { Bell, ChevronDown, Globe, RefreshCw, Search } from "lucide-react";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { CurrencyToggle } from "@/components/bc/currency-toggle";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuLabel,
  DropdownMenuRadioGroup,
  DropdownMenuRadioItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { toast } from "@/components/ui/toast";
import { newIdempotencyKey } from "@/lib/api/client";
import { mockLastScan, mockMe, REGIONS } from "@/lib/mock/account";
import { useRegionStore } from "@/lib/stores/region";
import { titleForPath } from "./nav";

function isTypingTarget(el: EventTarget | null): boolean {
  if (!(el instanceof HTMLElement)) return false;
  return el.isContentEditable || ["INPUT", "TEXTAREA", "SELECT"].includes(el.tagName);
}

function RegionSelector() {
  const { region, setRegion } = useRegionStore();
  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        aria-label="Region scope"
        className="flex cursor-pointer items-center gap-1.5 rounded-button border border-subtle px-2.5 py-1.5 text-label-s whitespace-nowrap text-secondary hover:border-strong"
      >
        <Globe aria-hidden size={14} strokeWidth={1.75} />
        <span className={region ? "num" : undefined}>{region ?? "All regions"}</span>
        <ChevronDown aria-hidden size={12} strokeWidth={1.75} />
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="max-h-[420px] w-[240px] overflow-y-auto">
        <DropdownMenuRadioGroup
          value={region ?? "all"}
          onValueChange={(v) => setRegion(v === "all" ? null : v)}
        >
          <DropdownMenuRadioItem value="all">All regions</DropdownMenuRadioItem>
          <DropdownMenuSeparator />
          <DropdownMenuLabel>Regions</DropdownMenuLabel>
          {REGIONS.map((r) => (
            <DropdownMenuRadioItem key={r.code} value={r.code}>
              <span className="num">{r.code}</span>
              <span className="text-tertiary">{r.name}</span>
            </DropdownMenuRadioItem>
          ))}
        </DropdownMenuRadioGroup>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

function SearchBox() {
  const router = useRouter();
  const inputRef = useRef<HTMLInputElement>(null);
  const [q, setQ] = useState("");

  // "/" focuses search from anywhere, unless the user is typing.
  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if (e.key === "/" && !e.metaKey && !e.ctrlKey && !isTypingTarget(e.target)) {
        e.preventDefault();
        inputRef.current?.focus();
      }
    }
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, []);

  return (
    <form
      role="search"
      onSubmit={(e) => {
        e.preventDefault();
        const term = q.trim();
        router.push(term ? `/app/inventory?q=${encodeURIComponent(term)}` : "/app/inventory");
      }}
      className="flex w-[180px] items-center gap-2 rounded-button border border-subtle bg-inset px-2.5 py-[5px] focus-within:border-strong min-[1400px]:w-[230px]"
    >
      <Search aria-hidden size={14} strokeWidth={1.75} className="shrink-0 text-tertiary" />
      <input
        ref={inputRef}
        type="search"
        value={q}
        onChange={(e) => setQ(e.target.value)}
        placeholder="Search resources"
        aria-label="Search resources"
        maxLength={128}
        className="min-w-0 flex-1 bg-transparent text-body-s text-primary outline-none placeholder:text-tertiary"
      />
      <kbd className="rounded-[5px] border border-strong px-1.5 font-mono text-mono-s text-tertiary">
        /
      </kbd>
    </form>
  );
}

function ScanNow() {
  const [busy, setBusy] = useState(false);
  return (
    <Button
      variant="primary"
      disabled={busy}
      onClick={() => {
        // One Idempotency-Key per click (CLAUDE.md rule 8). Real POST /scans comes later.
        const key = newIdempotencyKey();
        setBusy(true);
        setTimeout(() => {
          setBusy(false);
          toast.success("Scan queued", { description: `Request ${key.slice(0, 8)}` });
        }, 400);
      }}
    >
      <RefreshCw aria-hidden className={busy ? "animate-spin" : undefined} strokeWidth={1.75} />
      Scan now
    </Button>
  );
}

function Notifications() {
  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        aria-label="Notifications"
        className="cursor-pointer rounded-button p-1.5 text-secondary hover:bg-raised hover:text-primary"
      >
        <Bell aria-hidden size={18} strokeWidth={1.75} />
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="w-[280px]">
        <DropdownMenuLabel>Notifications</DropdownMenuLabel>
        <p className="px-2 pb-2 text-body-s text-secondary">You are all caught up.</p>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

export function TopBar() {
  const pathname = usePathname();
  const alias =
    mockMe.links.find((l) => l.id === mockMe.activeLinkId)?.accountAlias ?? "No account";
  const title = titleForPath(pathname);

  return (
    <header className="flex h-14 shrink-0 items-center justify-between gap-4 border-b border-subtle px-8">
      <nav aria-label="Breadcrumb">
        <ol className="flex items-center gap-2 text-label-m whitespace-nowrap">
          <li className="text-tertiary">{alias}</li>
          <li aria-hidden className="text-tertiary">
            ›
          </li>
          <li aria-current="page" className="text-primary">
            {title}
          </li>
        </ol>
      </nav>
      <div className="flex shrink-0 items-center gap-3.5">
        <p className="flex items-center gap-[7px] text-label-s whitespace-nowrap text-tertiary">
          <span aria-hidden className="size-1.5 rounded-full bg-mint" />
          Scanned {mockLastScan.minutesAgo} min ago
          <span className="hidden min-[1400px]:inline">· {mockLastScan.regionCount} regions</span>
        </p>
        <CurrencyToggle />
        <RegionSelector />
        <SearchBox />
        <ScanNow />
        <Notifications />
      </div>
    </header>
  );
}
