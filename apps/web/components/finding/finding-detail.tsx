"use client";

import {
  ChevronRight,
  Copy,
  ExternalLink,
  Globe,
  MessageSquare,
  RefreshCw,
  ShieldCheck,
  TriangleAlert,
} from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useState } from "react";
import { Money } from "@/components/bc/money";
import { SeverityBadge } from "@/components/bc/severity-badge";
import { ErrorState, Loading, Skeleton } from "@/components/bc/states";
import { Button } from "@/components/ui/button";
import { toast } from "@/components/ui/toast";
import type { Schemas } from "@/lib/api/client";
import { useFinding, useFindings, useRecheck, useReport } from "@/lib/api/hooks";
import { dateTime, shortDate, timeAgo } from "@/lib/format";
import { useSetPageTitle } from "@/lib/stores/page-title";
import { useNow } from "@/lib/use-now";
import { useQuickAskStore } from "@/lib/stores/quick-ask";
import { cn } from "@/lib/utils";
import { safeConsoleUrl } from "@/lib/validation";
import { ReportWrongDialog, SnoozeDialog } from "./finding-dialogs";

type Finding = Schemas["Finding"];

const CATEGORY_LABEL: Record<Schemas["FindingCategory"], string> = {
  security: "Security",
  billing: "Billing setup",
  burner: "Credit burner",
  anomaly: "Anomaly",
};

const HOURS_PER_MONTH = 730;

async function copy(text: string, what: string) {
  try {
    await navigator.clipboard.writeText(text);
    toast.success(`${what} copied`);
  } catch {
    toast.error("Couldn't copy. Select the text and copy it manually.");
  }
}

// -------------------------------------------------------------------- pieces

function CostCard({ f, burn }: { f: Finding; burn: number | undefined }) {
  const now = useNow();
  // Burned so far = monthly cost prorated by hours since first seen (integer cents).
  const hours = Math.max(0, Math.floor((now - new Date(f.firstSeenAt).getTime()) / 3_600_000));
  const burned = Math.round((f.estimatedMonthlyCents * hours) / HOURS_PER_MONTH);
  const share = burn && burn > 0 ? Math.round((f.estimatedMonthlyCents * 100) / burn) : 0;

  return (
    <div className="flex rounded-card border border-subtle bg-surface">
      {[
        {
          label: "Costs you",
          value: (
            <>
              <Money cents={f.estimatedMonthlyCents} />
              <span className="pb-1 num text-mono-m text-tertiary">/mo</span>
            </>
          ),
          hint: f.estimatedMonthlyRange ? (
            <>
              Between <Money cents={f.estimatedMonthlyRange.minCents} /> and{" "}
              <Money cents={f.estimatedMonthlyRange.maxCents} /> depending on usage
            </>
          ) : (
            "Estimated from public on-demand prices"
          ),
        },
        {
          label: "Burned so far",
          value: <Money cents={burned} balance />,
          hint: `since ${shortDate(f.firstSeenAt)}`,
        },
        {
          label: "Share of your burn",
          value: (
            <>
              {share}
              <span className="pb-1 num text-mono-m text-tertiary">%</span>
            </>
          ),
          hint:
            burn !== undefined ? (
              <>
                of <Money cents={burn} perMonth />
              </>
            ) : (
              "of your monthly burn"
            ),
        },
      ].map((c) => (
        <section
          key={c.label}
          aria-label={c.label}
          className="flex flex-1 flex-col gap-2 border-subtle px-5 py-[18px] not-last:border-r"
        >
          <h2 className="text-overline text-tertiary uppercase">{c.label}</h2>
          <span className="flex items-end gap-1.5 num text-mono-l text-primary">{c.value}</span>
          <p className="text-body-s text-secondary">{c.hint}</p>
        </section>
      ))}
    </div>
  );
}

function FixSteps({ steps }: { steps: Schemas["FixStep"][] }) {
  const ordered = [...steps].sort((a, b) => a.order - b.order);
  let n = 0;
  return (
    <section aria-labelledby="fix-heading" className="flex flex-col gap-3">
      <h2 id="fix-heading" className="text-heading-s text-primary">
        How to fix
      </h2>
      <ol className="flex flex-col gap-3">
        {ordered.map((s) =>
          s.kind === "cli" && s.command ? (
            <li
              key={s.order}
              className="overflow-hidden rounded-button-l border border-subtle bg-inset"
            >
              <div className="flex items-center justify-between border-b border-subtle px-3.5 py-2">
                <span className="num text-mono-s text-tertiary">
                  AWS CLI{s.title && s.title !== "AWS CLI" ? ` · ${s.title}` : ""}
                </span>
                <span className="flex items-center gap-2.5">
                  <span className="text-label-s text-amber-text">Review before running</span>
                  <button
                    type="button"
                    aria-label={`Copy command: ${s.title}`}
                    onClick={() => void copy(s.command!, "Command")}
                    className="cursor-pointer rounded-badge p-1 text-tertiary hover:bg-raised hover:text-primary"
                  >
                    <Copy aria-hidden size={14} strokeWidth={1.75} />
                  </button>
                </span>
              </div>
              {/* Commands come from curated per-check templates, never from the AI (loophole 13). */}
              <pre className="overflow-x-auto p-3.5 font-mono text-mono-m whitespace-pre text-primary">
                <code>{s.command}</code>
              </pre>
              {s.body ? (
                <p className="border-t border-subtle px-3.5 py-2 text-body-s text-tertiary">
                  {s.body}
                </p>
              ) : null}
            </li>
          ) : (
            <li key={s.order} className="flex items-start gap-3">
              <span className="flex size-[22px] shrink-0 items-center justify-center rounded-badge border border-subtle bg-raised num text-mono-s text-secondary">
                {++n}
              </span>
              <div className="flex min-w-0 flex-1 flex-col gap-1.5">
                <p className="text-body-m text-primary">
                  <span className="font-medium">{s.title}.</span> {s.body}
                </p>
                {s.consolePath ? (
                  <span className="flex items-center gap-1.5 self-start">
                    <span className="rounded-badge border border-subtle bg-inset px-2 py-0.5 num text-mono-s text-secondary">
                      {s.consolePath}
                    </span>
                    <button
                      type="button"
                      aria-label={`Copy console path: ${s.consolePath}`}
                      onClick={() => void copy(s.consolePath!, "Console path")}
                      className="cursor-pointer rounded-badge p-1 text-tertiary hover:bg-raised hover:text-primary"
                    >
                      <Copy aria-hidden size={12} strokeWidth={1.75} />
                    </button>
                  </span>
                ) : null}
              </div>
            </li>
          ),
        )}
      </ol>
    </section>
  );
}

function RecheckButton({ f }: { f: Finding }) {
  const recheck = useRecheck(f.id);
  const [result, setResult] = useState<Schemas["RecheckResult"]["outcome"] | null>(null);
  return (
    <>
      <Button
        variant="mint"
        disabled={recheck.isPending}
        onClick={() =>
          recheck.mutate(undefined, {
            onSuccess: (r) => {
              setResult(r.outcome);
              if (r.outcome === "fixed") {
                toast.success("Verified fixed", {
                  description: r.savedMonthlyCents > 0 ? "Your $ saved went up." : undefined,
                });
              } else if (r.outcome === "still_present") {
                toast.error("Still there", {
                  description: "The check still finds it. Follow the steps and try again.",
                });
              } else {
                toast.error("Couldn't re-check right now. Try again in a minute.");
              }
            },
            onError: () => toast.error("Couldn't re-check right now. Try again in a minute."),
          })
        }
      >
        <RefreshCw
          aria-hidden
          className={recheck.isPending ? "animate-spin" : undefined}
          strokeWidth={1.75}
        />
        {recheck.isPending ? "Re-checking…" : "I fixed it, re-check"}
      </Button>
      {result === "still_present" && !recheck.isPending ? (
        <span role="status" className="flex items-center gap-1.5 text-body-s text-amber-text">
          <TriangleAlert aria-hidden size={14} strokeWidth={1.75} />
          Still there
        </span>
      ) : null}
    </>
  );
}

function StatusBanner({ f }: { f: Finding }) {
  if (f.status === "fixed") {
    return (
      <div
        role="status"
        className="flex items-center gap-2.5 rounded-button-l border border-mint-border bg-mint-soft px-4 py-3 text-body-s text-mint-text"
      >
        <ShieldCheck aria-hidden size={18} strokeWidth={1.75} />
        Fixed and verified by re-check{f.fixedAt ? ` on ${shortDate(f.fixedAt)}` : ""}.
        {f.estimatedMonthlyCents > 0 ? (
          <>
            {" "}
            You save <Money cents={f.estimatedMonthlyCents} perMonth />.
          </>
        ) : null}
      </div>
    );
  }
  if (f.status === "snoozed" && f.snooze) {
    return (
      <div
        role="status"
        className="flex items-center gap-2.5 rounded-button-l border border-subtle bg-inset px-4 py-3 text-body-s text-secondary"
      >
        Marked as expected {timeAgo(f.snooze.createdAt)}:{" "}
        <span className="text-primary">“{f.snooze.reason}”</span>. It still counts toward your burn.
        Re-check once you delete it.
      </div>
    );
  }
  return null;
}

function Details({ f }: { f: Finding }) {
  const rows: [string, React.ReactNode, boolean?][] = [
    ["Check", f.checkId, true],
    ["Category", CATEGORY_LABEL[f.category]],
    ["Region", f.region ?? "global", true],
    ...f.evidence.map((e) => [e.label, e.value, true] as [string, string, boolean]),
    ["First seen", dateTime(f.firstSeenAt)],
    ["Last checked", timeAgo(f.lastSeenAt)],
    ["Price basis", "Public on-demand"],
  ];
  return (
    <section
      aria-label="Details"
      className="rounded-card border border-subtle bg-surface px-[18px] py-2.5"
    >
      <dl>
        {rows.map(([k, v, mono]) => (
          <div
            key={k}
            className="flex items-start justify-between gap-4 border-subtle py-2 not-last:border-b"
          >
            <dt className="text-body-s text-tertiary">{k}</dt>
            {/* Evidence values come from the scanned account: rendered as text only. */}
            <dd
              className={cn(
                "min-w-0 truncate text-right text-primary",
                mono ? "num text-mono-s" : "text-body-s",
              )}
            >
              {v}
            </dd>
          </div>
        ))}
      </dl>
    </section>
  );
}

function Related({ f }: { f: Finding }) {
  const open = useFindings({ status: ["open"], sort: "cost" });
  const related = (open.data?.items ?? [])
    .filter((x) => x.id !== f.id && x.region === f.region && x.estimatedMonthlyCents > 0)
    .slice(0, 3);
  if (related.length === 0) return null;
  return (
    <section
      aria-labelledby="related-heading"
      className="flex flex-col gap-3.5 rounded-card border border-subtle bg-surface p-[18px]"
    >
      <h2 id="related-heading" className="text-label-m text-primary">
        Related findings
      </h2>
      <ul className="flex flex-col">
        {related.map((r) => (
          <li key={r.id} className="border-subtle not-last:border-b">
            <Link
              href={`/app/findings/${r.id}`}
              className="-mx-2 flex items-center gap-2.5 rounded-badge px-2 py-2.5 hover:bg-raised"
            >
              <span className="flex min-w-0 flex-1 flex-col gap-px">
                <span className="truncate text-label-m text-primary">{r.title}</span>
                <span className="truncate num text-mono-s text-tertiary">
                  {r.resource?.awsResourceId}
                </span>
              </span>
              <Money cents={r.estimatedMonthlyCents} className="text-mono-s text-primary" />
              <ChevronRight aria-hidden size={14} strokeWidth={1.75} className="text-tertiary" />
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}

function DetailSkeleton() {
  return (
    <Loading label="Loading finding">
      <div className="flex gap-8">
        <div className="flex flex-1 flex-col gap-6">
          <Skeleton className="h-5 w-64" />
          <Skeleton className="h-9 w-96" />
          <Skeleton className="h-[110px] w-full rounded-card" />
          <Skeleton className="h-40 w-full" />
        </div>
        <Skeleton className="h-[320px] w-[320px] rounded-card" />
      </div>
    </Loading>
  );
}

// -------------------------------------------------------------------- screen

export function FindingDetail() {
  const { id } = useParams<{ id: string }>();
  const finding = useFinding(id);
  const report = useReport();
  const setQuickAskOpen = useQuickAskStore((s) => s.setOpen);
  const f = finding.data;
  useSetPageTitle(f?.title);

  if (finding.isPending) return <DetailSkeleton />;
  if (finding.isError || !f) {
    return (
      <ErrorState
        what="this finding"
        error={finding.error}
        onRetry={() => void finding.refetch()}
      />
    );
  }

  const consoleUrl = safeConsoleUrl(f.consoleUrl);
  const heading = f.region && !f.title.includes(f.region) ? `${f.title} in ${f.region}` : f.title;

  return (
    <div className="flex items-start gap-8">
      <article className="flex min-w-0 flex-1 flex-col gap-[26px]">
        <header className="flex flex-col gap-3">
          <p className="flex flex-wrap items-center gap-2.5 text-body-s text-tertiary">
            <SeverityBadge severity={f.status === "fixed" ? "fixed" : f.severity} />
            <span className="num text-mono-s">{f.checkId}</span>
            <span aria-hidden>·</span>
            <span>
              First seen {shortDate(f.firstSeenAt)}, {timeAgo(f.firstSeenAt)}
            </span>
          </p>
          <h1 className="text-heading-l text-primary">{heading}</h1>
          {f.resource ? (
            <p className="flex items-center gap-2 text-body-s text-tertiary">
              <Globe aria-hidden size={14} strokeWidth={1.75} />
              <span className="num text-mono-m text-secondary">{f.resource.awsResourceId}</span>
              {f.resource.region ? (
                <>
                  in <span className="num text-mono-m text-secondary">{f.resource.region}</span>
                </>
              ) : null}
              <button
                type="button"
                aria-label="Copy resource id"
                onClick={() => void copy(f.resource!.awsResourceId, "Resource id")}
                className="cursor-pointer rounded-badge p-1 hover:bg-raised hover:text-primary"
              >
                <Copy aria-hidden size={13} strokeWidth={1.75} />
              </button>
            </p>
          ) : null}
        </header>

        <StatusBanner f={f} />
        <CostCard f={f} burn={report.data?.burnMonthlyCents} />

        <section aria-labelledby="why-heading" className="flex flex-col gap-3">
          <h2 id="why-heading" className="text-heading-s text-primary">
            Why this costs money
          </h2>
          <p className="text-body-m text-secondary">{f.whatItIs}</p>
          <p className="text-body-m text-secondary">{f.whyItCosts}</p>
        </section>

        {f.fixSteps.length > 0 ? <FixSteps steps={f.fixSteps} /> : null}

        <div className="flex items-center gap-2.5 border-t border-subtle pt-[26px]">
          {f.status !== "fixed" ? <RecheckButton f={f} /> : null}
          {consoleUrl ? (
            <Button asChild variant="secondary">
              <a href={consoleUrl} target="_blank" rel="noopener noreferrer">
                <ExternalLink aria-hidden strokeWidth={1.75} />
                Open in AWS console
              </a>
            </Button>
          ) : null}
          <span className="flex-1" />
          {f.status === "open" ? <SnoozeDialog findingId={f.id} /> : null}
          <ReportWrongDialog findingId={f.id} />
        </div>
      </article>

      <aside className="flex w-[320px] shrink-0 flex-col gap-4">
        <Details f={f} />
        <Related f={f} />
        <Button variant="secondary" className="w-full" onClick={() => setQuickAskOpen(true)}>
          <MessageSquare aria-hidden strokeWidth={1.75} />
          Ask about this finding
        </Button>
      </aside>
    </div>
  );
}
