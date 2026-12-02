"use client";

import { ArrowUpRight, BadgeCheck, Check, ListChecks, RefreshCw } from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { EmptyState } from "@/components/bc/empty-state";
import { MoneyRange } from "@/components/bc/money-range";
import { costRange, sumRanges } from "@/lib/cost";
import { PageHeader } from "@/components/bc/page-header";
import { ErrorState, Loading, Skeleton } from "@/components/bc/states";
import { Button } from "@/components/ui/button";
import { toast } from "@/components/ui/toast";
import type { Schemas } from "@/lib/api/client";
import { usePlans, useRecheck, useReport, useStartTeardown, useTeardown } from "@/lib/api/hooks";
import { serviceLabel } from "@/lib/aws/services";
import { dateTime, timeAgo } from "@/lib/format";
import { cn } from "@/lib/utils";

type Item = Schemas["TeardownItem"];

function ItemRow({
  item,
  index,
  current,
  onRechecked,
}: {
  item: Item;
  index: number;
  current: boolean;
  onRechecked: () => void;
}) {
  const recheck = useRecheck(item.findingId ?? "");
  const gone = item.state === "gone";
  return (
    <li className="flex items-center gap-3 border-t border-subtle px-4 py-3">
      <span
        aria-hidden
        className={cn(
          "flex size-[18px] shrink-0 items-center justify-center rounded-[5px] border",
          gone
            ? "border-mint-border bg-mint-soft text-mint"
            : current
              ? "border-ember"
              : "border-strong",
        )}
      >
        {gone ? <Check size={12} strokeWidth={2.5} /> : null}
      </span>
      <span className="w-4 shrink-0 num text-mono-s text-tertiary">{index + 1}</span>
      <span className="flex min-w-0 flex-1 flex-col gap-px">
        <span className="truncate text-label-m text-primary">{item.label}</span>
        <span className="truncate num text-mono-s text-tertiary">
          {serviceLabel(item.service)} · {item.region ?? "global"}
        </span>
      </span>
      <span className="flex w-[120px] shrink-0 items-center gap-[7px] text-body-s text-secondary">
        <span aria-hidden className={cn("size-1.5 rounded-full", gone ? "bg-mint" : "bg-ember")} />
        {gone ? "Deleted" : item.state === "checking" ? "Checking" : "Still running"}
      </span>
      <span className="w-20 shrink-0 text-right">
        {gone || item.estimatedMonthlyCents === 0 ? (
          <span className="num text-mono-m text-tertiary">—</span>
        ) : (
          <MoneyRange
            cents={item.estimatedMonthlyCents}
            range={item.estimatedMonthlyRange}
            className="text-mono-m text-primary"
          />
        )}
      </span>
      <span className="flex w-[260px] shrink-0 justify-end gap-2">
        {gone ? (
          <span className="num text-mono-s text-tertiary">Verified</span>
        ) : item.findingId ? (
          <>
            <Button asChild variant="secondary">
              <Link href={`/app/findings/${item.findingId}`}>
                <ArrowUpRight aria-hidden strokeWidth={1.75} />
                Fix steps
              </Link>
            </Button>
            <Button
              variant="mint"
              disabled={recheck.isPending}
              aria-label={`Re-check ${item.label}`}
              onClick={() =>
                recheck.mutate(undefined, {
                  onSuccess: (r) => {
                    if (r.outcome === "fixed") {
                      toast.success("Verified gone");
                      onRechecked();
                    } else {
                      toast.error("Still there", {
                        description: "Delete it in AWS, then re-check.",
                      });
                    }
                  },
                  onError: () => toast.error("Couldn't re-check right now."),
                })
              }
            >
              <RefreshCw
                aria-hidden
                className={recheck.isPending ? "animate-spin" : undefined}
                strokeWidth={1.75}
              />
              {recheck.isPending ? "Checking…" : "Re-check"}
            </Button>
          </>
        ) : null}
      </span>
    </li>
  );
}

export function TeardownScreen() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const id = searchParams.get("id");
  const teardown = useTeardown(id);
  const start = useStartTeardown();
  const plans = usePlans();
  const report = useReport();
  const t = teardown.data;
  const plan = plans.data?.items.find((p) => p.id === t?.planId);

  function run(planId?: string | null) {
    start.mutate(planId ?? undefined, {
      onSuccess: (res) => router.replace(`${pathname}?id=${res.id}`),
      onError: () => toast.error("Couldn't run the teardown check."),
    });
  }

  const header = (
    <PageHeader
      title="Teardown check"
      description="Run this after a workshop. It lists everything still running, in the order to delete it."
      actions={
        <Button variant="primary" disabled={start.isPending} onClick={() => run(t?.planId)}>
          <RefreshCw
            aria-hidden
            className={start.isPending ? "animate-spin" : undefined}
            strokeWidth={1.75}
          />
          {t ? "Re-check all" : "Run teardown check"}
        </Button>
      }
    />
  );

  if (!id) {
    return (
      <>
        {header}
        <EmptyState
          icon={ListChecks}
          title="Finished a tutorial or workshop?"
          description="Run a teardown check to see what is still running and delete it in a safe order. Saved plans from the Plan page can be checked against what they created."
          action={
            <Button variant="secondary" disabled={start.isPending} onClick={() => run()}>
              {start.isPending ? "Checking…" : "Check the whole account"}
            </Button>
          }
        />
      </>
    );
  }

  if (teardown.isPending) {
    return (
      <>
        {header}
        <Loading label="Loading teardown checklist">
          <Skeleton className="h-[110px] w-full rounded-card" />
          <Skeleton className="h-[320px] w-full rounded-card" />
        </Loading>
      </>
    );
  }
  if (teardown.isError || !t) {
    return (
      <>
        {header}
        <ErrorState
          what="this teardown check"
          error={teardown.error}
          onRetry={() => void teardown.refetch()}
        />
      </>
    );
  }

  const gone = t.items.filter((i) => i.state === "gone").length;
  const running = t.items.filter((i) => i.state !== "gone");
  const burningRange = sumRanges(running.map(costRange));
  const burning = burningRange.minCents;
  const regions = [...new Set(running.map((i) => i.region ?? "global"))];
  const currentIndex = t.items.findIndex((i) => i.state !== "gone");
  const regionsScanned = report.data?.regionsScanned ?? 17;

  return (
    <>
      {header}

      {t.allClean ? (
        <div
          role="status"
          className="flex items-center gap-3 rounded-button-l border border-mint-border bg-mint-soft px-4 py-3"
        >
          <BadgeCheck aria-hidden size={20} strokeWidth={1.75} className="text-mint" />
          <p className="text-label-m text-mint-text">
            All clean. Nothing from this {plan ? "plan" : "check"} is still running. We&apos;ll keep
            watching daily.
          </p>
        </div>
      ) : null}

      <div className="flex rounded-card border border-subtle bg-surface">
        <section
          aria-label="Cleaned up"
          className="flex flex-1 flex-col gap-2 border-r border-subtle px-5 py-[18px]"
        >
          <h2 className="text-overline text-tertiary uppercase">Cleaned up</h2>
          <span className="flex items-end gap-1.5 num text-mono-l text-primary">
            {gone}
            <span className="pb-1 text-mono-m text-tertiary">of {t.items.length}</span>
          </span>
          <span className="h-1 w-full max-w-[220px] overflow-hidden rounded-pill bg-inset">
            <span
              className="block h-1 rounded-pill bg-mint"
              style={{
                width: `${t.items.length ? Math.round((gone * 100) / t.items.length) : 100}%`,
              }}
            />
          </span>
          <p className="text-body-s text-secondary">
            {plan ? plan.name : "Whole account"} · checked {timeAgo(t.createdAt)}
          </p>
        </section>
        <section
          aria-label="Still burning"
          className="flex flex-1 flex-col gap-2 border-r border-subtle px-5 py-[18px]"
        >
          <h2 className="text-overline text-tertiary uppercase">Still burning</h2>
          <span className="flex items-end gap-1.5 num text-mono-l">
            <MoneyRange
              cents={burning}
              range={burningRange}
              className={burningRange.maxCents > 0 ? "text-ember-text" : "text-mint-text"}
            />
            <span className="pb-1 text-mono-m text-tertiary">/mo</span>
          </span>
          <p className="text-body-s text-secondary">
            {running.length === 0
              ? "nothing left running"
              : `from ${running.length} ${running.length === 1 ? "resource" : "resources"} in ${regions.join(", ")}`}
          </p>
        </section>
        <section aria-label="Regions checked" className="flex flex-1 flex-col gap-2 px-5 py-[18px]">
          <h2 className="text-overline text-tertiary uppercase">Regions checked</h2>
          <span className="flex items-end gap-1.5 num text-mono-l text-primary">
            {regionsScanned}
            <span className="pb-1 text-mono-m text-tertiary">of {regionsScanned}</span>
          </span>
          <p className="text-body-s text-secondary">
            {regions.length > 0
              ? `leftovers only in ${regions.join(", ")}`
              : "no leftovers anywhere"}
          </p>
        </section>
      </div>

      <div className="flex items-start gap-5">
        <section
          aria-labelledby="order-heading"
          className="min-w-0 flex-1 overflow-hidden rounded-card border border-subtle bg-surface"
        >
          <div className="flex items-center justify-between px-4 py-3">
            <h2 id="order-heading" className="flex items-center gap-2 text-label-m text-primary">
              Delete in this order{" "}
              <span className="num text-mono-s text-tertiary">({t.items.length})</span>
            </h2>
            <span className="text-body-s text-tertiary">Earlier steps unblock later ones</span>
          </div>
          {t.items.length === 0 ? (
            <p className="border-t border-subtle px-4 py-8 text-center text-body-s text-tertiary">
              Nothing to delete.
            </p>
          ) : (
            <ol aria-label="Teardown checklist">
              {t.items.map((item, i) => (
                <ItemRow
                  key={item.id}
                  item={item}
                  index={i}
                  current={i === currentIndex}
                  onRechecked={() => run(t.planId)}
                />
              ))}
            </ol>
          )}
        </section>

        <aside className="flex w-[320px] shrink-0 flex-col gap-4">
          <section
            aria-label="Check details"
            className="rounded-card border border-subtle bg-surface px-[18px] py-2.5"
          >
            <dl>
              {[
                ["Plan", plan?.name ?? "Whole account"],
                ...(plan ? [["Saved", dateTime(plan.createdAt)]] : []),
                ["Last check", dateTime(t.createdAt)],
                ["Next auto-check", "With your daily scan"],
              ].map(([k, v]) => (
                <div
                  key={k}
                  className="flex justify-between gap-4 border-subtle py-2 not-last:border-b"
                >
                  <dt className="text-body-s text-tertiary">{k}</dt>
                  <dd className="truncate text-right text-body-s text-primary">{v}</dd>
                </div>
              ))}
            </dl>
          </section>
          <section
            aria-labelledby="clean-heading"
            className="flex flex-col gap-2 rounded-card border border-subtle bg-surface p-[18px]"
          >
            <h2 id="clean-heading" className="text-overline text-tertiary uppercase">
              When all {t.items.length} are gone
            </h2>
            <p className="flex items-center gap-2 text-body-s text-secondary">
              <span className="inline-flex items-center gap-1.5 rounded-badge bg-mint-soft px-2 py-0.5 text-label-s text-mint-text">
                <span aria-hidden className="size-1.5 rounded-full bg-mint" />
                All clean
              </span>
              badge for this {plan ? "plan" : "account"}
            </p>
            <p className="text-body-s text-tertiary">
              Each verified deletion adds its monthly cost to your $ saved total.
            </p>
          </section>
        </aside>
      </div>
    </>
  );
}
