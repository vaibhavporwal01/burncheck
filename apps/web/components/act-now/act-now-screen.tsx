"use client";

import { Copy, MessageSquare, RefreshCw, ShieldCheck } from "lucide-react";
import { EmptyState } from "@/components/bc/empty-state";
import { SeverityBadge } from "@/components/bc/severity-badge";
import { ErrorState, Loading, Skeleton } from "@/components/bc/states";
import { Button } from "@/components/ui/button";
import { toast } from "@/components/ui/toast";
import type { Schemas } from "@/lib/api/client";
import {
  useFinding,
  useIncidents,
  useRecheck,
  useReport,
  useUpdateIncidentStep,
} from "@/lib/api/hooks";
import { dateTime, timeAgo } from "@/lib/format";
import { useQuickAskStore } from "@/lib/stores/quick-ask";
import { cn } from "@/lib/utils";

type Incident = Schemas["Incident"];

const HEADLINE: Record<Incident["kind"], { title: string; lead: string }> = {
  leaked_key: {
    title: "An access key in your account was exposed",
    lead: "AWS found the key in a public place and restricted it. Work through these steps in order. Step 1 matters most.",
  },
  strange_region: {
    title: "Resources appeared in a region you never use",
    lead: "Something started resources where you have never worked. Treat it as a compromise until you know otherwise.",
  },
};

async function copy(text: string) {
  try {
    await navigator.clipboard.writeText(text);
    toast.success("Command copied");
  } catch {
    toast.error("Couldn't copy. Select the text and copy it manually.");
  }
}

function Steps({ incident }: { incident: Incident }) {
  const update = useUpdateIncidentStep(incident.id);
  const steps = [...incident.steps].sort((a, b) => a.order - b.order);
  const done = steps.filter((s) => s.done).length;
  const next = steps.find((s) => !s.done);

  return (
    <section
      aria-labelledby={`steps-${incident.id}`}
      className="overflow-hidden rounded-card border border-subtle bg-surface"
    >
      <h2
        id={`steps-${incident.id}`}
        className="flex items-center gap-2 border-b border-subtle px-4 py-3 text-label-m text-primary"
      >
        Do these now
        <span className="num text-mono-s text-tertiary">
          {done} of {steps.length} done
        </span>
      </h2>
      <ol>
        {steps.map((s) => (
          <li
            key={s.id}
            className="flex items-start gap-3.5 border-subtle px-4 py-3.5 not-last:border-b"
          >
            <input
              type="checkbox"
              id={`step-${s.id}`}
              checked={s.done}
              disabled={update.isPending}
              onChange={(e) =>
                update.mutate(
                  { stepId: s.id, done: e.target.checked },
                  { onError: () => toast.error("Couldn't save. Try again.") },
                )
              }
              className={cn(
                "mt-0.5 size-[18px] shrink-0 cursor-pointer accent-mint",
                next?.id === s.id && "outline-2 outline-offset-2 outline-ember",
              )}
            />
            <div className="flex min-w-0 flex-1 flex-col gap-1">
              <label
                htmlFor={`step-${s.id}`}
                className={cn(
                  "cursor-pointer text-label-m",
                  s.done ? "text-tertiary line-through" : "text-primary",
                )}
              >
                {s.order}. {s.title}
              </label>
              <p className="text-body-s text-secondary">{s.body}</p>
              {s.consolePath ? (
                <span className="self-start rounded-badge border border-subtle bg-inset px-2 py-0.5 num text-mono-s text-secondary">
                  {s.consolePath}
                </span>
              ) : null}
              {s.command ? (
                <div className="mt-1 overflow-hidden rounded-button-l border border-subtle bg-inset">
                  <div className="flex items-center justify-between border-b border-subtle px-3 py-1.5">
                    <span className="num text-mono-s text-tertiary">AWS CLI</span>
                    <span className="flex items-center gap-2">
                      <span className="text-label-s text-amber-text">Review before running</span>
                      <button
                        type="button"
                        aria-label={`Copy command for step ${s.order}`}
                        onClick={() => void copy(s.command!)}
                        className="cursor-pointer rounded-badge p-1 text-tertiary hover:bg-raised hover:text-primary"
                      >
                        <Copy aria-hidden size={13} strokeWidth={1.75} />
                      </button>
                    </span>
                  </div>
                  <pre className="overflow-x-auto p-3 font-mono text-mono-s whitespace-pre text-primary">
                    <code>{s.command}</code>
                  </pre>
                </div>
              ) : null}
            </div>
          </li>
        ))}
      </ol>
    </section>
  );
}

function IncidentView({ incident }: { incident: Incident }) {
  const finding = useFinding(incident.findingId);
  const recheck = useRecheck(incident.findingId);
  const report = useReport();
  const openQuickAsk = useQuickAskStore((s) => s.setOpen);
  const head = HEADLINE[incident.kind];

  return (
    <div className="flex items-start gap-5">
      <div className="flex min-w-0 flex-1 flex-col gap-5">
        <header className="flex flex-col gap-2.5">
          <p className="flex items-center gap-2.5 text-body-s text-tertiary">
            <SeverityBadge severity="critical" />
            <span className="num text-mono-s">{finding.data?.checkId ?? incident.kind}</span>
            <span aria-hidden>·</span>
            Detected {dateTime(incident.createdAt)}
          </p>
          <h1 className="text-heading-l text-primary">{head.title}</h1>
          <p className="text-body-m text-secondary">{head.lead}</p>
        </header>

        <Steps incident={incident} />

        <div className="flex items-center gap-2.5">
          <Button
            variant="mint"
            disabled={recheck.isPending}
            onClick={() =>
              recheck.mutate(undefined, {
                onSuccess: (r) =>
                  r.outcome === "fixed"
                    ? toast.success("Account looks clean", {
                        description: "The incident is resolved.",
                      })
                    : toast.error("Still flagged", {
                        description:
                          "Finish the steps above, then re-check. Ticking steps alone doesn't resolve it.",
                      }),
                onError: () => toast.error("Couldn't re-check right now."),
              })
            }
          >
            <RefreshCw
              aria-hidden
              className={recheck.isPending ? "animate-spin" : undefined}
              strokeWidth={1.75}
            />
            {recheck.isPending ? "Re-checking…" : "Re-check account"}
          </Button>
          <Button variant="ghost" onClick={() => openQuickAsk(true)}>
            <MessageSquare aria-hidden strokeWidth={1.75} />
            Ask about this
          </Button>
        </div>
      </div>

      <aside className="flex w-[340px] shrink-0 flex-col gap-4">
        {finding.data ? (
          <section
            aria-label="Incident details"
            className="rounded-card border border-subtle bg-surface px-[18px] py-2.5"
          >
            <dl>
              {finding.data.evidence.map((e) => (
                <div
                  key={e.label}
                  className="flex justify-between gap-4 border-subtle py-2 not-last:border-b"
                >
                  <dt className="text-body-s text-tertiary">{e.label}</dt>
                  {/* Evidence comes from the scanned account: text only. */}
                  <dd className="min-w-0 truncate text-right num text-mono-s text-primary">
                    {e.value}
                  </dd>
                </div>
              ))}
            </dl>
          </section>
        ) : (
          <Skeleton className="h-[160px] w-full rounded-card" />
        )}
        <section
          aria-labelledby="region-check"
          className="flex flex-col gap-2 rounded-card border border-subtle bg-surface p-[18px]"
        >
          <h2 id="region-check" className="text-overline text-tertiary uppercase">
            Strange region check
          </h2>
          <p className="flex items-center gap-2 text-body-s text-primary">
            <span aria-hidden className="size-1.5 rounded-full bg-mint" />
            No resources in regions you never use
          </p>
          <p className="text-body-s text-tertiary">
            {report.data ? `Scanned ${timeAgo(report.data.scannedAt)}. ` : ""}This runs again on
            every re-check.
          </p>
        </section>
      </aside>
    </div>
  );
}

export function ActNowScreen() {
  const incidents = useIncidents();
  const open = incidents.data?.items.filter((i) => i.status === "open") ?? [];

  if (incidents.isPending) {
    return (
      <Loading label="Loading incidents">
        <Skeleton className="h-9 w-96" />
        <Skeleton className="h-[360px] w-full rounded-card" />
      </Loading>
    );
  }
  if (incidents.isError) {
    return (
      <ErrorState
        what="incidents"
        error={incidents.error}
        onRetry={() => void incidents.refetch()}
      />
    );
  }
  if (open.length === 0) {
    return (
      <>
        <h1 className="text-heading-l text-primary">Act now</h1>
        <EmptyState
          icon={ShieldCheck}
          title="No critical incidents"
          description="If a key leaks or resources appear in a region you never use, this page walks you through it step by step."
        />
      </>
    );
  }
  return (
    <div className="flex flex-col gap-10">
      {open.map((i) => (
        <IncidentView key={i.id} incident={i} />
      ))}
    </div>
  );
}
