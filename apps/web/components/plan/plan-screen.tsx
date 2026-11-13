"use client";

import { Check, FileText, Link2, ListChecks, Plus, Sparkles, Zap } from "lucide-react";
import { useRouter } from "next/navigation";
import { useId, useState } from "react";
import { z } from "@/lib/zod";
import { EmptyState } from "@/components/bc/empty-state";
import { Money } from "@/components/bc/money";
import { PageHeader } from "@/components/bc/page-header";
import { Loading, Skeleton } from "@/components/bc/states";
import { Button } from "@/components/ui/button";
import { toast } from "@/components/ui/toast";
import { ApiError, type Schemas } from "@/lib/api/client";
import { usePreview, useSavePlan, useStartTeardown } from "@/lib/api/hooks";
import { cn } from "@/lib/utils";

type Preview = Schemas["TutorialPreview"];
const HOURS_PER_MONTH = 730;
const SESSION_HOURS = 3;

const urlSchema = z
  .string()
  .trim()
  .max(2048, "That link is too long.")
  .refine((v) => {
    try {
      return new URL(v).protocol === "https:";
    } catch {
      return false;
    }
  }, "Paste a full https:// link to the tutorial.");
const textSchema = z
  .string()
  .trim()
  .min(20, "Paste at least a few steps (20+ characters).")
  .max(20000, "That is too long. Paste the steps that create resources.");

/** Per-unit hourly price in dollars with 4 decimals, from integer cents (no float money). */
export function hourlyRate(monthlyCents: number, count: number): string {
  const tenThousandths = Math.round((monthlyCents * 100) / (Math.max(1, count) * HOURS_PER_MONTH));
  return `${Math.floor(tenThousandths / 10000)}.${String(tenThousandths % 10000).padStart(4, "0")}`;
}

const CONFIDENCE: Record<Preview["confidence"], { label: string; tone: string }> = {
  high: { label: "High", tone: "text-mint-text" },
  medium: { label: "Medium", tone: "text-amber-text" },
  low: { label: "Low", tone: "text-red-text" },
};

function Cell({
  label,
  children,
  hint,
}: {
  label: string;
  children: React.ReactNode;
  hint: React.ReactNode;
}) {
  return (
    <section
      aria-label={label}
      className="flex flex-1 flex-col gap-2 border-subtle px-5 py-[18px] not-last:border-r"
    >
      <h3 className="text-overline text-tertiary uppercase">{label}</h3>
      <span className="flex items-end gap-1.5 num text-mono-l">{children}</span>
      <p className="text-body-s text-secondary">{hint}</p>
    </section>
  );
}

function Result({ preview }: { preview: Preview }) {
  const router = useRouter();
  const save = useSavePlan();
  const teardown = useStartTeardown();
  const [planId, setPlanId] = useState<string | null>(null);
  const [done, setDone] = useState<Set<number>>(new Set());
  const session = Math.round((preview.totalMonthlyCents * SESSION_HOURS) / HOURS_PER_MONTH);
  const source = preview.sourceUrl
    ? new URL(preview.sourceUrl).hostname.replace(/^www\./, "")
    : "Pasted steps";
  const cheaper = preview.resources.filter((r) => r.cheaperOption);

  return (
    <>
      <div className="flex items-center justify-between gap-4">
        <div className="flex min-w-0 flex-col gap-0.5">
          <h2 className="truncate text-heading-m text-primary">{preview.title}</h2>
          <p className="text-body-s text-tertiary">
            {source} · {preview.resources.length} resources found
          </p>
        </div>
        <div className="flex shrink-0 gap-2">
          <Button
            variant="secondary"
            disabled={!!planId || save.isPending}
            onClick={() =>
              save.mutate(
                { previewId: preview.id },
                {
                  onSuccess: (p) => {
                    setPlanId(p.id);
                    toast.success("Saved as plan", {
                      description: "Run “Check my cleanup” after you build.",
                    });
                  },
                  onError: () => toast.error("Couldn't save the plan."),
                },
              )
            }
          >
            {planId ? (
              <Check aria-hidden strokeWidth={1.75} />
            ) : (
              <Plus aria-hidden strokeWidth={1.75} />
            )}
            {planId ? "Saved" : save.isPending ? "Saving…" : "Save as plan"}
          </Button>
          <Button
            variant="secondary"
            disabled={!planId || teardown.isPending}
            title={planId ? undefined : "Save as plan first"}
            onClick={() =>
              teardown.mutate(planId!, {
                onSuccess: (t) => router.push(`/app/teardown?id=${t.id}`),
                onError: () => toast.error("Couldn't start the cleanup check."),
              })
            }
          >
            <ListChecks aria-hidden strokeWidth={1.75} />
            {teardown.isPending ? "Checking…" : "Check my cleanup"}
          </Button>
        </div>
      </div>

      {/* Runway deliberately not on this screen (DECISIONS #5). */}
      <div className="flex rounded-card border border-subtle bg-surface">
        <Cell
          label="If left running"
          hint={
            <>
              about <Money cents={preview.totalMonthlyCents} balance /> a month
            </>
          }
        >
          <Money cents={preview.totalMonthlyCents} className="text-ember-text" />
          <span className="pb-1 text-mono-m text-tertiary">/mo</span>
        </Cell>
        <Cell label={`For a ${SESSION_HOURS}-hour session`} hint="if you delete everything after">
          <Money cents={session} balance className="text-primary" />
        </Cell>
        <Cell
          label="Confidence"
          hint={`${preview.resources.length} of ${preview.resources.length} resources matched to prices`}
        >
          <span className={CONFIDENCE[preview.confidence].tone}>
            {CONFIDENCE[preview.confidence].label}
          </span>
        </Cell>
      </div>

      <div className="flex items-start gap-5">
        <section
          aria-labelledby="res-heading"
          className="min-w-0 flex-1 overflow-hidden rounded-card border border-subtle bg-surface"
        >
          <h3
            id="res-heading"
            className="flex items-center gap-2 px-4 py-3 text-label-m text-primary"
          >
            Resources this tutorial creates
            <span className="num text-mono-s text-tertiary">({preview.resources.length})</span>
          </h3>
          <table className="w-full border-collapse text-body-s">
            <thead>
              <tr className="border-t border-subtle bg-inset text-overline text-tertiary uppercase">
                <th scope="col" className="px-4 py-2 text-left font-medium">
                  Resource
                </th>
                <th scope="col" className="w-10 px-2 py-2 text-right font-medium">
                  Qty
                </th>
                <th scope="col" className="w-24 px-4 py-2 text-left font-medium">
                  Region
                </th>
                <th scope="col" className="w-24 px-2 py-2 text-right font-medium">
                  $ / hour
                </th>
                <th scope="col" className="w-24 px-4 py-2 text-right font-medium">
                  $ / month
                </th>
              </tr>
            </thead>
            <tbody>
              {preview.resources.map((r, i) => (
                <tr key={i} className="border-t border-subtle">
                  <td className="px-4 py-[11px]">
                    <span className="flex flex-col gap-px">
                      <span className="text-label-m text-primary">{r.resourceType}</span>
                      {r.size ? (
                        <span className="num text-mono-s text-tertiary">{r.size}</span>
                      ) : null}
                    </span>
                  </td>
                  <td className="px-2 text-right num text-mono-m text-secondary">{r.count}</td>
                  <td className="px-4 num text-mono-s whitespace-nowrap text-secondary">
                    {r.region ?? "—"}
                  </td>
                  <td className="px-2 text-right num text-mono-m text-secondary">
                    {hourlyRate(r.estimatedMonthlyCents, r.count)}
                  </td>
                  <td className="px-4 text-right">
                    <Money cents={r.estimatedMonthlyCents} className="text-mono-m text-primary" />
                  </td>
                </tr>
              ))}
              <tr className="border-t border-subtle bg-inset">
                <th
                  scope="row"
                  colSpan={4}
                  className="px-4 py-3 text-left text-label-m font-medium text-primary"
                >
                  Total if left running
                </th>
                <td className="px-4 text-right">
                  <Money cents={preview.totalMonthlyCents} className="text-mono-m text-primary" />
                </td>
              </tr>
            </tbody>
          </table>
          <p className="flex gap-2 border-t border-subtle px-4 py-2.5 text-body-s text-tertiary">
            <Sparkles aria-hidden size={14} strokeWidth={1.75} className="mt-[3px] shrink-0" />
            AI reads the tutorial and lists resources. Every price comes from the pricing engine.
            Estimate, not a bill.
          </p>
        </section>

        <aside className="flex w-[340px] shrink-0 flex-col gap-4">
          {cheaper.length > 0 ? (
            <section
              aria-labelledby="cheaper-heading"
              className="flex flex-col gap-3.5 rounded-card border border-subtle bg-surface p-[18px]"
            >
              <h3 id="cheaper-heading" className="text-label-m text-primary">
                Cheaper ways to follow it
              </h3>
              <ul className="flex flex-col">
                {cheaper.map((r) => {
                  const [title, desc] = r.cheaperOption!.label.split(" · ");
                  const saves = r.estimatedMonthlyCents - r.cheaperOption!.estimatedMonthlyCents;
                  return (
                    <li
                      key={r.resourceType}
                      className="flex items-start gap-3 border-subtle py-3 not-last:border-b first:pt-0 last:pb-0"
                    >
                      <span className="flex min-w-0 flex-1 flex-col gap-0.5 text-body-s">
                        <span className="text-label-m text-primary">{title}</span>
                        {desc ? <span className="text-tertiary">{desc}</span> : null}
                      </span>
                      <span className="num text-mono-m text-mint-text">
                        −<Money cents={saves} />
                      </span>
                    </li>
                  );
                })}
              </ul>
            </section>
          ) : null}

          <section
            aria-labelledby="cleanup-heading"
            className="flex flex-col gap-3 rounded-card border border-subtle bg-surface p-[18px]"
          >
            <div className="flex items-start justify-between">
              <h3 id="cleanup-heading" className="text-label-m text-primary">
                Cleanup order
              </h3>
              <span className="num text-mono-s text-tertiary">
                {preview.cleanupChecklist.length} steps
              </span>
            </div>
            <ol className="flex flex-col gap-2.5">
              {preview.cleanupChecklist.map((item, i) => (
                <li key={i}>
                  <label className="flex cursor-pointer items-center gap-2.5 text-body-s text-primary">
                    <input
                      type="checkbox"
                      checked={done.has(i)}
                      onChange={(e) =>
                        setDone((d) => {
                          const n = new Set(d);
                          if (e.target.checked) n.add(i);
                          else n.delete(i);
                          return n;
                        })
                      }
                      className="size-[18px] shrink-0 accent-ember"
                    />
                    <span className="w-3 num text-mono-s text-tertiary">{i + 1}</span>
                    <span className={cn("flex-1", done.has(i) && "text-tertiary line-through")}>
                      {item}
                    </span>
                  </label>
                </li>
              ))}
            </ol>
          </section>

          <section
            aria-label="Assumptions"
            className="rounded-card border border-subtle bg-surface px-[18px] py-2.5"
          >
            <ul>
              {preview.assumptions.map((a) => (
                <li
                  key={a}
                  className="border-subtle py-2 text-body-s text-secondary not-last:border-b"
                >
                  {a}
                </li>
              ))}
            </ul>
          </section>
        </aside>
      </div>
    </>
  );
}

export function PlanScreen() {
  const preview = usePreview();
  const [mode, setMode] = useState<"url" | "text">("url");
  const [value, setValue] = useState("");
  const [error, setError] = useState<string | null>(null);
  const inputId = useId();
  const errorId = useId();

  function estimate(e?: React.FormEvent) {
    e?.preventDefault();
    const parsed = (mode === "url" ? urlSchema : textSchema).safeParse(value);
    if (!parsed.success) {
      setError(parsed.error.issues[0]?.message ?? "Invalid input");
      return;
    }
    setError(null);
    preview.mutate(mode === "url" ? { url: parsed.data } : { text: parsed.data }, {
      onError: (err) =>
        setError(
          err instanceof ApiError && err.status === 422
            ? "We couldn't find any AWS resources in this tutorial. We never guess, so nothing was estimated."
            : err instanceof ApiError && err.status === 429
              ? "Daily limit reached, resets at midnight."
              : err instanceof ApiError && err.status === 503
                ? "The estimator is busy. Try again in a few minutes."
                : "Couldn't estimate this tutorial. Try again.",
        ),
    });
  }

  const Icon = mode === "url" ? Link2 : FileText;

  return (
    <>
      <PageHeader
        title="Plan"
        description="Paste a tutorial before you build. See what it creates, what it costs, and how to clean it up."
      />

      <form onSubmit={estimate} noValidate className="flex flex-col gap-2">
        <div
          className={cn(
            "flex gap-2.5 rounded-card border border-subtle bg-surface py-2 pr-2 pl-3.5 focus-within:border-strong",
            mode === "url" ? "items-center" : "items-start",
          )}
        >
          <Icon
            aria-hidden
            size={16}
            strokeWidth={1.75}
            className={cn("shrink-0 text-tertiary", mode === "text" && "mt-2")}
          />
          <label htmlFor={inputId} className="sr-only">
            {mode === "url" ? "Tutorial link" : "Tutorial steps"}
          </label>
          {mode === "url" ? (
            <input
              id={inputId}
              type="url"
              inputMode="url"
              value={value}
              onChange={(e) => setValue(e.target.value)}
              placeholder="https://… link to a tutorial or workshop"
              aria-invalid={error ? true : undefined}
              aria-describedby={error ? errorId : undefined}
              maxLength={2048}
              className="min-w-0 flex-1 bg-transparent py-1 font-mono text-mono-m text-primary outline-none placeholder:font-sans placeholder:text-tertiary"
            />
          ) : (
            <textarea
              id={inputId}
              value={value}
              onChange={(e) => setValue(e.target.value)}
              rows={6}
              placeholder="Paste the tutorial steps or commands"
              aria-invalid={error ? true : undefined}
              aria-describedby={error ? errorId : undefined}
              maxLength={20000}
              className="min-w-0 flex-1 resize-y bg-transparent py-1.5 font-mono text-mono-m text-primary outline-none placeholder:font-sans placeholder:text-tertiary"
            />
          )}
          <button
            type="button"
            onClick={() => {
              setMode(mode === "url" ? "text" : "url");
              setValue("");
              setError(null);
            }}
            className="shrink-0 cursor-pointer rounded-[7px] border border-subtle px-2.5 py-[5px] text-label-s text-secondary hover:border-strong hover:text-primary"
          >
            {mode === "url" ? "Paste steps instead" : "Paste a link instead"}
          </button>
          <Button type="submit" variant="primary" disabled={preview.isPending}>
            <Zap aria-hidden strokeWidth={1.75} />
            {preview.isPending ? "Estimating…" : "Estimate cost"}
          </Button>
        </div>
        {error ? (
          <p id={errorId} role="alert" className="text-body-s text-red-text">
            {error}
          </p>
        ) : null}
      </form>

      {preview.isPending ? (
        <Loading label="Reading the tutorial">
          <p className="flex items-center gap-2 text-body-s text-tertiary">
            <Sparkles aria-hidden size={14} strokeWidth={1.75} className="text-ember" />
            Reading the tutorial and pricing each resource…
          </p>
          <Skeleton className="h-[110px] w-full rounded-card" />
          <Skeleton className="h-[300px] w-full rounded-card" />
        </Loading>
      ) : preview.data ? (
        <Result key={preview.data.id} preview={preview.data} />
      ) : (
        <EmptyState
          icon={ListChecks}
          title="Know the cost before you start"
          description="Paste a tutorial link or its steps. You'll see every resource it creates, the monthly cost if you forget it, and the cleanup order."
        />
      )}
    </>
  );
}
