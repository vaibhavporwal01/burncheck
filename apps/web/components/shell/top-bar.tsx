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
import { ApiError } from "@/lib/api/client";
import { useActiveLink, useReport, useTriggerScan } from "@/lib/api/hooks";
import { REGIONS } from "@/lib/aws/regions";
import { timeAgo } from "@/lib/format";
import { useRegionStore } from "@/lib/stores/region";
import { usePageTitle } from "@/lib/stores/page-title";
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
  // POST /scans with one Idempotency-Key per click (CLAUDE.md rule 8).
  const scan = useTriggerScan();
  const busy = scan.isPending;
  return (
    <Button
      variant="primary"
      disabled={busy}
      onClick={() =>
        scan.mutate(undefined, {
          onSuccess: () =>
            toast.success("Scan queued", {
              description: "Results appear as each region finishes.",
            }),
          onError: (err) =>
            toast.error(
              err instanceof ApiError && err.status === 429
                ? "You can scan once a minute. Try again shortly."
                : "Couldn't start a scan.",
            ),
        })
      }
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
  const { link } = useActiveLink();
  const report = useReport();
  const alias = link?.accountAlias ?? "";
  const pageTitle = usePageTitle((s) => s.title);
  const title = titleForPath(pathname);

  return (
    <header className="flex h-14 shrink-0 items-center justify-between gap-4 border-b border-subtle px-8">
      <nav aria-label="Breadcrumb" className="min-w-0 flex-1 overflow-hidden">
        <ol className="flex min-w-0 items-center gap-2 text-label-m whitespace-nowrap">
          <li className="text-tertiary">{alias}</li>
          <li aria-hidden className="text-tertiary">
            ›
          </li>
          {pageTitle && title === "Finding" ? (
            <>
              <li className="hidden text-tertiary min-[1400px]:block">Findings</li>
              <li aria-hidden className="hidden text-tertiary min-[1400px]:block">
                ›
              </li>
              <li aria-current="page" className="min-w-0 truncate text-primary">
                {pageTitle}
              </li>
            </>
          ) : (
            <li aria-current="page" className="text-primary">
              {title}
            </li>
          )}
        </ol>
      </nav>
      <div className="flex shrink-0 items-center gap-3.5">
        <p
          className="flex items-center gap-[7px] text-label-s whitespace-nowrap text-tertiary"
          title={
            report.data
              ? `Scanned ${timeAgo(report.data.scannedAt)} · ${report.data.regionsScanned} regions`
              : undefined
          }
        >
          <span
            aria-hidden
            className={
              report.data?.status === "partial"
                ? "size-1.5 rounded-full bg-amber"
                : "size-1.5 rounded-full bg-mint"
            }
          />
          {/* Below 1400px (and on detail pages, as in Figma) only the dot shows; the text stays for screen readers. */}
          <span
            className={
              pageTitle && title === "Finding" ? "sr-only" : "sr-only min-[1400px]:not-sr-only"
            }
          >
            {report.data
              ? `Scanned ${timeAgo(report.data.scannedAt)} · ${report.data.regionsScanned} regions`
              : "Not scanned yet"}
          </span>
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
