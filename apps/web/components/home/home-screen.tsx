"use client";

import {
  AlertTriangle,
  ArrowRight,
  Check,
  ChevronDown,
  ChevronRight,
  FileDown,
  ListFilter,
  PartyPopper,
  Sparkles,
} from "lucide-react";
import Link from "next/link";
import { useMemo, useState } from "react";
import { EmptyState } from "@/components/bc/empty-state";
import { Money } from "@/components/bc/money";
import { MoneyRange } from "@/components/bc/money-range";
import { RunwayBasis } from "@/components/bc/runway-basis";
import { PageHeader } from "@/components/bc/page-header";
import { SeverityBadge } from "@/components/bc/severity-badge";
import { ErrorState, Loading, Skeleton } from "@/components/bc/states";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuRadioGroup,
  DropdownMenuRadioItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import type { Schemas } from "@/lib/api/client";
import { useFindings, useHistory, useInventory, useReport, useRunway } from "@/lib/api/hooks";
import { regionName } from "@/lib/aws/regions";
import { serviceLabel } from "@/lib/aws/services";
import { centsToDecimal, downloadCsv, toCsv } from "@/lib/csv";
import { costRange, sumRanges, type CentsRange } from "@/lib/cost";
import { shortDate } from "@/lib/format";
import { RUNWAY_TONE, runwayPercent } from "@/lib/runway";
import { cn } from "@/lib/utils";

type FindingSummary = Schemas["FindingSummary"];
type Tab = "all" | Schemas["FindingCategory"];
type Sort = "cost" | "severity" | "newest";

const TABS: { id: Tab; label: string }[] = [
  { id: "all", label: "All" },
  { id: "security", label: "Security" },
  { id: "billing", label: "Billing setup" },
  { id: "burner", label: "Credit burners" },
  { id: "anomaly", label: "Anomaly" },
];

const SORT_LABEL: Record<Sort, string> = {
  cost: "$/month",
  severity: "Severity",
  newest: "Newest",
};

// -------------------------------------------------------------------- summary

function ScoreRing({ score }: { score: number }) {
  const r = 14;
  const c = 2 * Math.PI * r;
  return (
    <svg width="34" height="34" viewBox="0 0 34 34" aria-hidden className="-rotate-90">
      <circle cx="17" cy="17" r={r} fill="none" strokeWidth="4" className="stroke-inset" />
      <circle
        cx="17"
        cy="17"
        r={r}
        fill="none"
        strokeWidth="4"
        strokeLinecap="round"
        strokeDasharray={`${(score / 100) * c} ${c}`}
        className={score >= 80 ? "stroke-mint" : score >= 50 ? "stroke-amber" : "stroke-ember"}
      />
    </svg>
  );
}

function Cell({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <section
      aria-label={label}
      className="flex min-w-0 flex-1 flex-col gap-2 border-subtle px-5 py-[18px] not-last:border-r"
    >
      <h2 className="text-overline text-tertiary uppercase">{label}</h2>
      {children}
    </section>
  );
}

function Big({ children, className }: { children: React.ReactNode; className?: string }) {
  return <span className={cn("num text-mono-l", className)}>{children}</span>;
}

function Unit({ children }: { children: React.ReactNode }) {
  return <span className="pb-1 num text-mono-m text-tertiary">{children}</span>;
}

function Summary({
  report,
  runway,
  history,
}: {
  report: Schemas["Report"];
  runway: Schemas["Runway"] | undefined;
  history: Schemas["History"] | undefined;
}) {
  const s = report.findingsBySeverity;
  const actual = history?.points.filter((p) => !p.projected) ?? [];
  const today = actual.at(-1);
  const yesterday = actual.at(-2);
  const delta = today && yesterday ? today.burnMonthlyCents - yesterday.burnMonthlyCents : 0;
  const fixedThisMonth = history?.fixed.length ?? s.fixed;

  return (
    <div className="flex rounded-card border border-subtle bg-surface">
      <Cell label="Account score">
        <div className="flex items-center gap-3">
          <ScoreRing score={report.score} />
          <span className="flex items-end gap-1.5">
            <Big className="text-primary">{report.score}</Big>
            <Unit>/100</Unit>
          </span>
        </div>
        <p className="text-body-s text-secondary">
          {s.critical} critical · {s.high} high · {s.medium} medium · {s.low} low
        </p>
      </Cell>
      <Cell label="Monthly burn">
        <span className="flex items-end gap-1.5">
          <Big className="text-primary">
            <MoneyRange cents={report.burnMonthlyCents} range={report.burnMonthlyRange} />
          </Big>
          <Unit>/mo</Unit>
        </span>
        <p className="flex items-center gap-1.5 text-body-s text-secondary">
          {delta !== 0 ? (
            <span
              className={cn("num text-mono-s", delta > 0 ? "text-ember-text" : "text-mint-text")}
            >
              {delta > 0 ? "+" : "−"}
              <Money cents={Math.abs(delta)} />
            </span>
          ) : null}
          {delta !== 0 ? "since yesterday" : "no change since yesterday"}
        </p>
      </Cell>
      <Cell label="Credits runway">
        {runway ? (
          <>
            <span className="flex items-end gap-1.5">
              <Big className={RUNWAY_TONE[runway.status].text}>{runway.daysLeft ?? "—"}</Big>
              <Unit>days</Unit>
            </span>
            <span className="h-1 w-full max-w-[200px] overflow-hidden rounded-pill bg-inset">
              <span
                className={cn("block h-1 rounded-pill", RUNWAY_TONE[runway.status].bar)}
                style={{ width: `${runwayPercent(runway)}%` }}
              />
            </span>
            <p className="text-body-s text-secondary">
              <Money cents={runway.creditsRemainingCents} balance /> left
              {runway.projectedRunOutOn ? ` · runs out ${shortDate(runway.projectedRunOutOn)}` : ""}
            </p>
            <RunwayBasis runway={runway} />
          </>
        ) : (
          <Skeleton className="h-8 w-24" />
        )}
      </Cell>
      <Cell label="Saved this month">
        <Big className="text-mint-text">
          <MoneyRange cents={history?.savedTotalCents ?? 0} range={history?.savedTotalRange} />
        </Big>
        <p className="text-body-s text-secondary">
          {fixedThisMonth} {fixedThisMonth === 1 ? "finding" : "findings"} fixed and verified
        </p>
      </Cell>
    </div>
  );
}

// -------------------------------------------------------------------- findings

function FindingRow({ f }: { f: FindingSummary }) {
  const sub = f.resource ? f.resource.awsResourceId : f.checkId;
  return (
    <li className="border-t border-subtle">
      <Link
        href={`/app/findings/${f.id}`}
        className="flex items-center gap-4 px-4 py-[11px] hover:bg-raised focus-visible:bg-raised"
      >
        <span className="w-[84px] shrink-0">
          <SeverityBadge severity={f.severity} />
        </span>
        <span className="flex min-w-0 flex-1 flex-col gap-px">
          <span className="truncate text-label-m text-primary">{f.title}</span>
          <span className="truncate num text-mono-s text-tertiary">{sub}</span>
        </span>
        <span className="w-[100px] shrink-0 num text-mono-s text-secondary">
          {f.region ?? "global"}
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
        <ChevronRight aria-hidden size={14} strokeWidth={1.75} className="shrink-0 text-tertiary" />
      </Link>
    </li>
  );
}

function FindingsCard({ findings }: { findings: FindingSummary[] }) {
  const [tab, setTab] = useState<Tab>("all");
  const [sort, setSort] = useState<Sort>("cost");

  const counts = useMemo(() => {
    const c: Record<Tab, number> = {
      all: findings.length,
      security: 0,
      billing: 0,
      burner: 0,
      anomaly: 0,
    };
    for (const f of findings) c[f.category] += 1;
    return c;
  }, [findings]);

  const shown = useMemo(() => {
    const rank = { critical: 0, high: 1, medium: 2, low: 3 } as const;
    const list = findings.filter((f) => tab === "all" || f.category === tab);
    return [...list].sort((a, b) =>
      sort === "severity"
        ? rank[a.severity] - rank[b.severity] || b.estimatedMonthlyCents - a.estimatedMonthlyCents
        : sort === "newest"
          ? b.firstSeenAt.localeCompare(a.firstSeenAt)
          : // $/month first, but a critical finding always leads: it is urgent even at $0.
            Number(b.severity === "critical") - Number(a.severity === "critical") ||
            b.estimatedMonthlyCents - a.estimatedMonthlyCents ||
            rank[a.severity] - rank[b.severity],
    );
  }, [findings, tab, sort]);

  return (
    <section
      aria-labelledby="findings-heading"
      className="min-w-0 flex-1 overflow-hidden rounded-card border border-subtle bg-surface"
    >
      <h2 id="findings-heading" className="sr-only">
        Open findings
      </h2>
      <div className="flex items-center justify-between px-3 py-2.5">
        <div role="tablist" aria-label="Finding category" className="flex gap-1">
          {TABS.filter((t) => t.id === "all" || counts[t.id] > 0).map((t) => (
            <button
              key={t.id}
              role="tab"
              type="button"
              aria-selected={tab === t.id}
              onClick={() => setTab(t.id)}
              className={cn(
                "flex cursor-pointer items-center gap-1.5 rounded-[7px] border px-2.5 py-[4px] text-label-s",
                tab === t.id
                  ? "border-strong bg-raised text-primary"
                  : "border-transparent text-secondary hover:text-primary",
              )}
            >
              {t.label}
              <span className="num text-mono-s text-tertiary">{counts[t.id]}</span>
            </button>
          ))}
        </div>
        <DropdownMenu>
          <DropdownMenuTrigger className="flex cursor-pointer items-center gap-1.5 rounded-badge px-1.5 py-1 text-label-s text-secondary hover:text-primary">
            <ListFilter aria-hidden size={14} strokeWidth={1.75} />
            Sort: {SORT_LABEL[sort]}
            <ChevronDown aria-hidden size={14} strokeWidth={1.75} />
          </DropdownMenuTrigger>
          <DropdownMenuContent align="end">
            <DropdownMenuRadioGroup value={sort} onValueChange={(v) => setSort(v as Sort)}>
              {(Object.keys(SORT_LABEL) as Sort[]).map((k) => (
                <DropdownMenuRadioItem key={k} value={k}>
                  {SORT_LABEL[k]}
                </DropdownMenuRadioItem>
              ))}
            </DropdownMenuRadioGroup>
          </DropdownMenuContent>
        </DropdownMenu>
      </div>
      <div
        aria-hidden
        className="flex gap-4 border-t border-subtle bg-inset px-4 py-2 text-overline text-tertiary uppercase"
      >
        <span className="w-[84px]">Severity</span>
        <span className="flex-1">Finding</span>
        <span className="w-[100px]">Region</span>
        <span className="w-24 text-right">$ / month</span>
        <span className="w-[14px]" />
      </div>
      {shown.length > 0 ? (
        <ul aria-label="Findings">
          {shown.map((f) => (
            <FindingRow key={f.id} f={f} />
          ))}
        </ul>
      ) : (
        <p className="border-t border-subtle px-4 py-8 text-center text-body-s text-tertiary">
          Nothing open in this category.
        </p>
      )}
    </section>
  );
}

// -------------------------------------------------------------------- side cards

function BurnByService({ report }: { report: Schemas["Report"] }) {
  const rows = report.burnByService ?? [];
  const max = Math.max(1, ...rows.map((r) => r.monthlyCents));
  return (
    <section
      aria-labelledby="burn-heading"
      className="flex flex-col gap-3.5 rounded-card border border-subtle bg-surface p-[18px]"
    >
      <div className="flex items-start justify-between">
        <h2 id="burn-heading" className="text-label-m text-primary">
          Burn by service
        </h2>
        <span className="num text-mono-s text-tertiary">$/mo</span>
      </div>
      {rows.length === 0 ? (
        <p className="text-body-s text-tertiary">Nothing is costing money right now.</p>
      ) : (
        <ul className="flex flex-col gap-3.5">
          {rows.map((r) => (
            <li key={r.service} className="flex items-center gap-3">
              <span className="w-[92px] shrink-0 truncate text-body-s text-secondary">
                {serviceLabel(r.service)}
              </span>
              <span className="h-1.5 w-[120px] shrink-0 overflow-hidden rounded-pill bg-inset">
                <span
                  className="block h-1.5 rounded-pill bg-ember"
                  style={{ width: `${Math.max(2, Math.round((r.monthlyCents * 120) / max))}px` }}
                />
              </span>
              <span className="flex-1 text-right">
                <MoneyRange
                  cents={r.monthlyCents}
                  range={r.monthlyRange}
                  className="text-mono-s text-primary"
                />
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

function Regions({ resources, scanned }: { resources: Schemas["Resource"][]; scanned: number }) {
  const byRegion = new Map<string, CentsRange>();
  for (const r of resources) {
    if (r.region && r.estimatedMonthlyCents > 0) {
      byRegion.set(r.region, sumRanges([byRegion.get(r.region) ?? sumRanges([]), costRange(r)]));
    }
  }
  const rows = [...byRegion.entries()].sort((a, b) => b[1].maxCents - a[1].maxCents);
  const dots = ["bg-ember", "bg-amber", "bg-blue"];
  const clean = Math.max(0, scanned - rows.length);
  return (
    <section
      aria-labelledby="regions-heading"
      className="flex flex-col gap-3 rounded-card border border-subtle bg-surface p-[18px]"
    >
      <div className="flex items-start justify-between">
        <h2 id="regions-heading" className="text-label-m text-primary">
          Regions
        </h2>
        <span className="num text-mono-s text-tertiary">{scanned} scanned</span>
      </div>
      <ul className="flex flex-col gap-3">
        {rows.map(([region, range], i) => (
          <li key={region} className="flex items-center justify-between">
            <span className="flex items-center gap-2">
              <span aria-hidden className={cn("size-1.5 rounded-full", dots[i] ?? "bg-tertiary")} />
              <span className="num text-mono-s text-primary">{region}</span>
              <span className="text-body-s text-tertiary">{regionName(region)}</span>
            </span>
            <MoneyRange cents={range.minCents} range={range} className="text-mono-s text-primary" />
          </li>
        ))}
        <li className="flex items-center justify-between">
          <span className="flex items-center gap-2">
            <span aria-hidden className="size-1.5 rounded-full bg-mint" />
            <span className="num text-mono-s text-primary">{clean} others</span>
          </span>
          <span className="num text-mono-s text-mint-text">clean</span>
        </li>
      </ul>
    </section>
  );
}

// -------------------------------------------------------------------- screen

function exportCsv(findings: FindingSummary[]) {
  const rows = [
    ["severity", "title", "check", "region", "resource", "monthly_usd"],
    ...findings.map((f) => [
      f.severity,
      f.title,
      f.checkId,
      f.region ?? "global",
      f.resource?.awsResourceId ?? "",
      centsToDecimal(f.estimatedMonthlyCents),
    ]),
  ];
  downloadCsv(`burncheck-findings-${new Date().toISOString().slice(0, 10)}.csv`, toCsv(rows));
}

function HomeSkeleton() {
  return (
    <Loading label="Loading your report">
      <Skeleton className="h-[110px] w-full rounded-card" />
      <div className="flex gap-5">
        <Skeleton className="h-[420px] flex-1 rounded-card" />
        <Skeleton className="h-[420px] w-[320px] rounded-card" />
      </div>
    </Loading>
  );
}

export function HomeScreen() {
  const report = useReport();
  const findings = useFindings({ status: ["open"], sort: "cost" });
  const runway = useRunway();
  const history = useHistory("30d");
  const inventory = useInventory({ sort: "cost_desc" });

  const open = findings.data?.items ?? [];
  const critical = open.find((f) => f.severity === "critical");
  const regionsWithCost = new Set(
    (inventory.data?.pages.flatMap((p) => p.items) ?? [])
      .filter((r) => r.estimatedMonthlyCents > 0 && r.region)
      .map((r) => r.region),
  ).size;

  const description = report.data
    ? `${open.length} open ${open.length === 1 ? "finding" : "findings"}. ${regionsWithCost} of ${report.data.regionsScanned} regions have running resources.`
    : "Your latest scan report.";

  return (
    <>
      <PageHeader
        title="Home"
        description={description}
        actions={
          <>
            <Button asChild variant="secondary">
              <Link href="/app/teardown">
                <Check aria-hidden strokeWidth={1.75} />
                Teardown check
              </Link>
            </Button>
            <Button
              variant="secondary"
              disabled={open.length === 0}
              onClick={() => exportCsv(open)}
            >
              <FileDown aria-hidden strokeWidth={1.75} />
              Export report
            </Button>
          </>
        }
      />

      {critical ? (
        <div
          role="alert"
          className="flex items-center gap-3 rounded-button-l bg-red-soft px-4 py-3"
        >
          <AlertTriangle
            aria-hidden
            size={18}
            strokeWidth={1.75}
            className="shrink-0 text-red-text"
          />
          <div className="flex min-w-0 flex-1 flex-col gap-px text-body-s">
            <p className="text-label-m text-red-text">{critical.title}</p>
            <p className="text-secondary">
              This is critical. Follow the Act now steps before fixing anything else.
            </p>
          </div>
          <Button asChild variant="danger">
            <Link href="/app/act-now">
              <ArrowRight aria-hidden strokeWidth={1.75} />
              Act now
            </Link>
          </Button>
        </div>
      ) : null}

      {report.isPending || findings.isPending ? (
        <HomeSkeleton />
      ) : report.isError || findings.isError ? (
        <ErrorState
          what="your report"
          error={report.error ?? findings.error}
          onRetry={() => {
            void report.refetch();
            void findings.refetch();
          }}
        />
      ) : (
        <>
          <Summary report={report.data} runway={runway.data} history={history.data} />
          <div className="flex items-start gap-5">
            {open.length === 0 ? (
              <EmptyState
                className="flex-1 bg-surface"
                icon={PartyPopper}
                title="All clean"
                description="Nothing is burning credits or open to the internet. We'll keep watching daily."
              />
            ) : (
              <FindingsCard findings={open} />
            )}
            <div className="flex w-[320px] shrink-0 flex-col gap-5">
              <BurnByService report={report.data} />
              <Regions
                resources={inventory.data?.pages.flatMap((p) => p.items) ?? []}
                scanned={report.data.regionsScanned}
              />
              <p className="flex gap-2 text-body-s text-tertiary">
                <Sparkles aria-hidden size={14} strokeWidth={1.75} className="mt-[3px] shrink-0" />
                Estimates use public AWS prices. They are not a bill.
              </p>
            </div>
          </div>
        </>
      )}
    </>
  );
}
