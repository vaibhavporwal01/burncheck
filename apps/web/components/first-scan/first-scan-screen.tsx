"use client";

import { useQueryClient } from "@tanstack/react-query";
import { AlertTriangle, ArrowRight, Check, LoaderCircle, RotateCw } from "lucide-react";
import Link from "next/link";
import { useEffect, useMemo, useRef, useState } from "react";
import { Money } from "@/components/bc/money";
import { MoneyRange } from "@/components/bc/money-range";
import { costRange, sumRanges } from "@/lib/cost";
import { SeverityBadge } from "@/components/bc/severity-badge";
import { ErrorState, Skeleton } from "@/components/bc/states";
import { OnboardingShell } from "@/components/onboarding/onboarding-shell";
import { Button } from "@/components/ui/button";
import type { Schemas } from "@/lib/api/client";
import { useLink, useScan } from "@/lib/api/hooks";
import { maskAccountId } from "@/lib/format";
import type { RegionProgress, ScanProgressState } from "@/lib/scan/use-scan-progress";
import { useScanProgress } from "@/lib/scan/use-scan-progress";
import { cn } from "@/lib/utils";

const SEVERITY_ORDER = { critical: 0, high: 1, medium: 2, low: 3, fixed: 4 } as const;
const TOP_FINDINGS = 3;

/** Seconds since mount, ticking every 100 ms until `stopped`. */
function useElapsed(stopped: boolean): number {
  const start = useRef<number | null>(null);
  const [ms, setMs] = useState(0);
  useEffect(() => {
    start.current ??= Date.now();
    if (stopped) return;
    const t = setInterval(() => setMs(Date.now() - (start.current ?? Date.now())), 100);
    return () => clearInterval(t);
  }, [stopped]);
  return ms;
}

// -------------------------------------------------------------------- regions

function RegionCard({ r }: { r: RegionProgress }) {
  const busy = r.state === "running" || r.state === "retrying";
  return (
    <li
      data-state={r.state}
      className={cn(
        "flex flex-col gap-1 rounded-card border bg-surface px-3 py-2.5",
        busy ? "border-ember" : r.state === "failed" ? "border-amber" : "border-subtle",
        r.state === "queued" && "opacity-60",
      )}
    >
      <span className="flex items-center justify-between gap-2">
        <span className="num text-mono-s text-primary">{r.region}</span>
        {r.state === "done" ? (
          <Check aria-hidden size={14} strokeWidth={2} className="text-mint" />
        ) : busy ? (
          <LoaderCircle aria-hidden size={14} strokeWidth={2} className="animate-spin text-ember" />
        ) : r.state === "failed" ? (
          <AlertTriangle aria-hidden size={14} strokeWidth={2} className="text-amber" />
        ) : (
          <span aria-hidden className="size-1.5 rounded-full bg-strong" />
        )}
      </span>
      <span className="text-body-s text-tertiary">
        {r.state === "done" ? (
          r.findingsCount === 0 ? (
            "clean"
          ) : (
            <>
              <span className="num">{r.findingsCount}</span>{" "}
              {r.findingsCount === 1 ? "finding" : "findings"}
              {r.monthlyCents > 0 ? (
                <>
                  {" · "}
                  <Money
                    cents={r.monthlyCents}
                    perMonth
                    className={r.monthlyCents >= 5000 ? "text-ember-text" : "text-amber-text"}
                  />
                </>
              ) : null}
            </>
          )
        ) : r.state === "running" ? (
          <>
            scanning <span className="num">{r.checksDone}</span> of{" "}
            <span className="num">{r.checksTotal}</span> checks
          </>
        ) : r.state === "retrying" ? (
          "retrying"
        ) : r.state === "failed" ? (
          "couldn't scan, will retry"
        ) : (
          "queued"
        )}
      </span>
    </li>
  );
}

// -------------------------------------------------------------------- found so far

function FoundSoFar({
  findings,
  complete,
}: {
  findings: Schemas["FindingSummary"][];
  complete: boolean;
}) {
  const top = useMemo(
    () =>
      [...findings]
        .sort(
          (a, b) =>
            b.estimatedMonthlyCents - a.estimatedMonthlyCents ||
            SEVERITY_ORDER[a.severity] - SEVERITY_ORDER[b.severity],
        )
        .slice(0, TOP_FINDINGS),
    [findings],
  );
  const total = sumRanges(findings.map(costRange));
  const more = findings.length - top.length;

  return (
    <section
      aria-labelledby="found-so-far"
      className="flex flex-col rounded-card border border-subtle bg-surface"
    >
      <header className="flex items-center justify-between px-4 py-3">
        <h2 id="found-so-far" className="text-label-m text-primary">
          {complete ? "Found" : "Found so far"}{" "}
          <span className="num text-tertiary">({findings.length})</span>
        </h2>
        <MoneyRange
          cents={total.minCents}
          range={total}
          perMonth
          className="text-mono-m text-primary"
        />
      </header>
      {findings.length === 0 ? (
        <p className="border-t border-subtle px-4 py-3 text-body-s text-tertiary">
          Nothing yet. Findings appear here as each check finishes.
        </p>
      ) : (
        <ul>
          {top.map((f) => (
            <li
              key={f.id}
              className="flex items-center gap-4 border-t border-subtle px-4 py-[11px]"
            >
              <span className="w-[84px] shrink-0">
                <SeverityBadge severity={f.severity} />
              </span>
              <span className="flex min-w-0 flex-1 flex-col gap-px">
                <span className="truncate text-label-m text-primary">{f.title}</span>
                <span className="truncate num text-mono-s text-blue-text">
                  {f.resource?.awsResourceId ?? f.checkId}
                </span>
              </span>
              <span className="w-24 shrink-0 text-right">
                {f.estimatedMonthlyCents > 0 ? (
                  <MoneyRange
                    cents={f.estimatedMonthlyCents}
                    range={f.estimatedMonthlyRange}
                    className="text-mono-m text-primary"
                  />
                ) : (
                  <span className="num text-mono-m text-tertiary" aria-label="No direct cost">
                    —
                  </span>
                )}
              </span>
            </li>
          ))}
        </ul>
      )}
      {more > 0 ? (
        <p className="border-t border-subtle px-4 py-3 text-body-s text-tertiary">
          <span className="num">{more}</span> more.{" "}
          {complete
            ? "See them all in your report."
            : "The full report opens when the scan finishes."}
        </p>
      ) : null}
    </section>
  );
}

// -------------------------------------------------------------------- right column

function CheckRow({
  label,
  done,
  children,
}: {
  label: string;
  done: boolean;
  children: React.ReactNode;
}) {
  return (
    <li className="flex items-center justify-between gap-3 border-t border-subtle py-2.5 first:border-t-0">
      <span className="text-label-m text-primary">{label}</span>
      <span className="flex items-center gap-2 text-body-s text-tertiary">
        {children}
        {done ? (
          <Check aria-label="done" size={14} strokeWidth={2} className="text-mint" />
        ) : (
          <LoaderCircle aria-hidden size={14} strokeWidth={2} className="animate-spin text-ember" />
        )}
      </span>
    </li>
  );
}

function ChecksCard({ s }: { s: ScanProgressState }) {
  const regionsDone = s.regions.filter((r) => r.state === "done").length;
  const burnersDone = regionsDone === s.regions.length;
  return (
    <section aria-labelledby="checks" className="rounded-card border border-subtle bg-surface p-4">
      <h2 id="checks" className="text-overline text-tertiary uppercase">
        Checks
      </h2>
      <ul className="mt-2">
        <CheckRow label="Security" done={s.global.security.done === s.global.security.total}>
          <span className="num">
            {s.global.security.done} of {s.global.security.total}
          </span>
        </CheckRow>
        <CheckRow label="Billing setup" done={s.global.billing.done === s.global.billing.total}>
          <span className="num">
            {s.global.billing.done} of {s.global.billing.total}
          </span>
        </CheckRow>
        <CheckRow label="Credit burners" done={burnersDone}>
          <span className="num">
            {regionsDone} of {s.regions.length}
          </span>{" "}
          regions
        </CheckRow>
        <CheckRow label="Strange regions" done={s.complete}>
          {s.complete ? null : "after burners"}
        </CheckRow>
      </ul>
    </section>
  );
}

// -------------------------------------------------------------------- screen

export function FirstScanScreen({ scanId }: { scanId: string | null }) {
  const scan = useScan(scanId);
  const progress = useScanProgress(scan.data ? scan.data.id : null);
  const elapsed = useElapsed(progress.complete);
  const queryClient = useQueryClient();

  const link = useLink(scan.data?.linkId ?? null).data;
  const done = progress.regions.filter((r) => r.state === "done").length;
  const total = progress.regions.length;
  const pct = progress.complete ? 100 : Math.round((done / total) * 100);

  // The report, links and runway all change when the first scan lands.
  useEffect(() => {
    if (progress.complete) void queryClient.invalidateQueries();
  }, [progress.complete, queryClient]);

  if (!scanId || scan.isError) {
    return (
      <OnboardingShell step={3}>
        <div className="flex flex-1 flex-col items-start gap-4">
          <ErrorState what="this scan" error={scan.error ?? new Error("Missing scan id")} />
          <Button asChild variant="secondary">
            <Link href="/app">Go to your dashboard</Link>
          </Button>
        </div>
      </OnboardingShell>
    );
  }

  return (
    <OnboardingShell step={3}>
      <div className="flex min-w-0 flex-1 flex-col gap-6">
        <header className="flex flex-col gap-2">
          {link ? (
            <p className="flex items-center gap-2 text-body-s text-secondary">
              <span aria-hidden className="size-2 rounded-full bg-mint" />
              Connected to {link.accountAlias ?? "your account"}
              <span className="num text-mono-s text-tertiary">
                · {maskAccountId(link.accountId)}
              </span>
            </p>
          ) : null}
          <h1 className="text-heading-l text-primary">
            {progress.complete ? "Your first scan is done" : "Scanning your account"}
          </h1>
          <p className="text-body-m text-secondary">
            Read-only. Results appear as each region finishes.
          </p>
        </header>

        {!scan.data ? (
          <div role="status" aria-label="Loading scan" className="flex flex-col gap-4">
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-[260px] w-full rounded-card" />
          </div>
        ) : (
          <>
            <div className="flex flex-col gap-2">
              <div className="flex items-baseline justify-between">
                <p className="text-label-m text-primary">
                  <span className="num">{done}</span> of <span className="num">{total}</span>{" "}
                  regions
                </p>
                <p className="num text-mono-s text-tertiary">{(elapsed / 1000).toFixed(1)} s</p>
              </div>
              <div
                role="progressbar"
                aria-label="Scan progress"
                aria-valuemin={0}
                aria-valuemax={100}
                aria-valuenow={pct}
                className="h-1.5 overflow-hidden rounded-full bg-inset"
              >
                <div
                  className={cn(
                    "h-full rounded-full transition-[width] duration-300",
                    progress.complete ? "bg-mint" : "bg-ember",
                  )}
                  style={{ width: `${pct}%` }}
                />
              </div>
            </div>

            {progress.troubled.length > 0 ? (
              <div
                role="status"
                className="flex items-start gap-2 rounded-card bg-amber-soft px-4 py-3 text-body-s text-amber-text"
              >
                <RotateCw aria-hidden size={16} strokeWidth={1.75} className="mt-px shrink-0" />
                <p>
                  <span className="num">{progress.troubled.length}</span>{" "}
                  {progress.troubled.length === 1 ? "region" : "regions"} couldn&apos;t be scanned;
                  retrying. <span className="num">({progress.troubled.join(", ")})</span>
                </p>
              </div>
            ) : null}

            <ul aria-label="Regions" className="grid grid-cols-3 gap-2">
              {progress.regions.map((r) => (
                <RegionCard key={r.region} r={r} />
              ))}
            </ul>

            <FoundSoFar findings={progress.findings} complete={progress.complete} />

            {progress.complete ? (
              <div className="flex items-center gap-4">
                <Button asChild variant="primary" size="lg">
                  <Link href="/app">
                    View your report
                    <ArrowRight aria-hidden strokeWidth={1.75} />
                  </Link>
                </Button>
                <p className="text-body-s text-tertiary">
                  Scanned <span className="num">{total}</span> regions in{" "}
                  <span className="num">{(elapsed / 1000).toFixed(1)}</span> s.
                </p>
              </div>
            ) : null}
          </>
        )}
      </div>

      <aside className="flex w-[340px] shrink-0 flex-col gap-4">
        <ChecksCard s={progress} />
        <section
          aria-labelledby="while-you-wait"
          className="rounded-card border border-subtle bg-surface p-4"
        >
          <h2 id="while-you-wait" className="text-overline text-tertiary uppercase">
            While you wait
          </h2>
          <p className="mt-2 text-body-s text-secondary">
            Every call in this scan is a List, Describe or Get. You can see each one in CloudTrail
            under a session name that starts with{" "}
            <span className="num text-mono-s text-primary">burncheck-</span>.
          </p>
        </section>
      </aside>
    </OnboardingShell>
  );
}
