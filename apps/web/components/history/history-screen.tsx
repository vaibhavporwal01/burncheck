"use client";

import { Table2 } from "lucide-react";
import { useMemo, useState } from "react";
import {
  CartesianGrid,
  Line,
  LineChart,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { useFxRate } from "@/components/bc/money";
import { MoneyRange } from "@/components/bc/money-range";
import { RunwayBasis } from "@/components/bc/runway-basis";
import { isRange } from "@/lib/cost";
import { PageHeader } from "@/components/bc/page-header";
import { SeverityBadge } from "@/components/bc/severity-badge";
import { ErrorState, Loading, Skeleton } from "@/components/bc/states";
import type { Schemas } from "@/lib/api/client";
import { useHistory, useRunway } from "@/lib/api/hooks";
import { shortDate } from "@/lib/format";
import { formatMoney } from "@/lib/money";
import { useCurrency } from "@/lib/stores/currency";
import { cn } from "@/lib/utils";

type Range = "30d" | "90d" | "12m";
type View = "runway" | "burn";
type Point = Schemas["HistoryPoint"];

const RANGES: { id: Range; label: string }[] = [
  { id: "30d", label: "30 days" },
  { id: "90d", label: "90 days" },
  { id: "12m", label: "12 months" },
];

function Segmented<T extends string>({
  label,
  options,
  value,
  onChange,
}: {
  label: string;
  options: { id: T; label: string }[];
  value: T;
  onChange: (v: T) => void;
}) {
  return (
    <div
      role="radiogroup"
      aria-label={label}
      className="inline-flex gap-0.5 rounded-[9px] border border-subtle bg-inset p-[3px]"
    >
      {options.map((o) => (
        <button
          key={o.id}
          type="button"
          role="radio"
          aria-checked={value === o.id}
          onClick={() => onChange(o.id)}
          className={cn(
            "cursor-pointer rounded-[7px] border px-2.5 py-[4px] text-label-s",
            value === o.id
              ? "border-strong bg-raised text-primary"
              : "border-transparent text-secondary hover:text-primary",
          )}
        >
          {o.label}
        </button>
      ))}
    </div>
  );
}

function Stat({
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
      <h2 className="text-overline text-tertiary uppercase">{label}</h2>
      <span className="flex items-end gap-1.5 num text-mono-l">{children}</span>
      <p className="text-body-s text-secondary">{hint}</p>
    </section>
  );
}

/** Day-over-day burn changes worth calling out under the chart. */
function burnEvents(points: Point[]) {
  const actual = points.filter((p) => !p.projected);
  const events: { date: string; delta: number }[] = [];
  for (let i = 1; i < actual.length; i++) {
    const delta = actual[i]!.burnMonthlyCents - actual[i - 1]!.burnMonthlyCents;
    if (Math.abs(delta) >= 500) events.push({ date: actual[i]!.date, delta });
  }
  return events.slice(-4);
}

function ChartTooltip({
  active,
  payload,
  label,
  fmt,
  what,
}: {
  active?: boolean;
  payload?: { value?: number | null; dataKey?: string }[];
  label?: string;
  fmt: (c: number) => string;
  what: string;
}) {
  const v = payload?.find((p) => typeof p.value === "number");
  if (!active || !v || typeof v.value !== "number" || !label) return null;
  const projected = v.dataKey === "projected";
  return (
    <div className="rounded-badge border border-subtle bg-raised px-2.5 py-1.5 text-label-s shadow-float">
      <p className="text-tertiary">
        {shortDate(label)}
        {projected ? " · projected" : ""}
      </p>
      <p className="num text-mono-s text-primary">
        {what}: {fmt(v.value)}
      </p>
    </div>
  );
}

function HistoryChart({ points, runOut }: { points: Point[]; runOut: string | null }) {
  const [view, setView] = useState<View>("runway");
  const [showTable, setShowTable] = useState(false);
  const currency = useCurrency();
  const rate = useFxRate();
  const inr = currency === "INR" && rate !== null;
  const fmt = (c: number, balance = false) =>
    formatMoney(c, inr ? "INR" : "USD", inr ? rate : undefined, { balance });

  // Runway: actual credits solid, projection dashed, joined at today.
  const data = useMemo(() => {
    const lastActual = points.filter((p) => !p.projected).at(-1)?.date;
    return points.map((p) => ({
      date: p.date,
      actual: !p.projected ? p.creditsRemainingCents : null,
      projected: p.projected || p.date === lastActual ? p.creditsRemainingCents : null,
      burn: !p.projected ? p.burnMonthlyCents : null,
    }));
  }, [points]);
  const burnData = data.filter((d) => d.burn !== null);
  const events = burnEvents(points);

  const axis = { fill: "var(--text-tertiary)", fontSize: 12, fontFamily: "var(--font-mono)" };

  return (
    <section
      aria-labelledby="chart-heading"
      className="flex flex-col gap-4 rounded-card border border-subtle bg-surface p-5"
    >
      <div className="flex items-center justify-between gap-4">
        <h2 id="chart-heading" className="text-label-m text-primary">
          {view === "runway" ? "Credits runway" : "Monthly burn rate"}
        </h2>
        <div className="flex items-center gap-3">
          {view === "runway" ? (
            <span className="flex items-center gap-3 text-body-s text-tertiary" aria-hidden>
              <span className="flex items-center gap-1.5">
                <span className="h-0.5 w-4 rounded-pill bg-blue" /> Credits left
              </span>
              <span className="flex items-center gap-1.5">
                <span className="h-0 w-4 border-t-2 border-dashed border-blue" /> Projected
              </span>
            </span>
          ) : null}
          <Segmented
            label="Chart"
            value={view}
            onChange={setView}
            options={[
              { id: "runway", label: "Runway" },
              { id: "burn", label: "Burn rate" },
            ]}
          />
          <button
            type="button"
            aria-pressed={showTable}
            onClick={() => setShowTable((s) => !s)}
            className="flex cursor-pointer items-center gap-1.5 rounded-badge px-1.5 py-1 text-label-s text-secondary hover:text-primary"
          >
            <Table2 aria-hidden size={14} strokeWidth={1.75} />
            {showTable ? "Hide table" : "Table"}
          </button>
        </div>
      </div>

      <div
        className="h-[220px] w-full"
        role="img"
        aria-label={
          view === "runway"
            ? `Credits remaining over time${runOut ? `, projected to run out ${shortDate(runOut)}` : ""}`
            : "Monthly burn rate over time"
        }
      >
        <ResponsiveContainer width="100%" height="100%">
          {view === "runway" ? (
            <LineChart data={data} margin={{ top: 8, right: 12, bottom: 0, left: 0 }}>
              <CartesianGrid vertical={false} stroke="var(--border-subtle)" />
              <XAxis
                dataKey="date"
                tickFormatter={shortDate}
                tick={axis}
                axisLine={false}
                tickLine={false}
                minTickGap={48}
              />
              <YAxis
                tickFormatter={(v: number) => fmt(v)}
                tick={axis}
                axisLine={false}
                tickLine={false}
                width={64}
              />
              <ReferenceLine y={0} stroke="var(--border-strong)" />
              {runOut ? (
                <ReferenceLine
                  x={runOut}
                  stroke="var(--amber-solid)"
                  strokeDasharray="3 3"
                  label={{
                    value: `Runs out ${shortDate(runOut)}`,
                    position: "insideTopRight",
                    fill: "var(--amber-text)",
                    fontSize: 12,
                  }}
                />
              ) : null}
              <Tooltip
                content={<ChartTooltip fmt={(c) => fmt(c, true)} what="Credits" />}
                cursor={{ stroke: "var(--border-strong)" }}
              />
              <Line
                dataKey="actual"
                stroke="var(--blue-solid)"
                strokeWidth={2}
                dot={false}
                connectNulls={false}
                isAnimationActive={false}
              />
              <Line
                dataKey="projected"
                stroke="var(--blue-solid)"
                strokeWidth={2}
                strokeDasharray="5 4"
                dot={false}
                isAnimationActive={false}
              />
            </LineChart>
          ) : (
            <LineChart data={burnData} margin={{ top: 8, right: 12, bottom: 0, left: 0 }}>
              <CartesianGrid vertical={false} stroke="var(--border-subtle)" />
              <XAxis
                dataKey="date"
                tickFormatter={shortDate}
                tick={axis}
                axisLine={false}
                tickLine={false}
                minTickGap={48}
              />
              <YAxis
                tickFormatter={(v: number) => fmt(v)}
                tick={axis}
                axisLine={false}
                tickLine={false}
                width={64}
              />
              <Tooltip
                content={<ChartTooltip fmt={(c) => `${fmt(c)}/mo`} what="Burn" />}
                cursor={{ stroke: "var(--border-strong)" }}
              />
              <Line
                type="stepAfter"
                dataKey="burn"
                stroke="var(--ember-solid)"
                strokeWidth={2}
                dot={false}
                isAnimationActive={false}
              />
            </LineChart>
          )}
        </ResponsiveContainer>
      </div>

      {events.length > 0 ? (
        <ul aria-label="Burn changes" className="flex flex-wrap gap-2 border-t border-subtle pt-4">
          {events.map((e) => (
            <li
              key={e.date}
              className={cn(
                "flex items-center gap-2 rounded-badge px-2.5 py-1 text-label-s",
                e.delta > 0 ? "bg-ember-soft text-ember-text" : "bg-mint-soft text-mint-text",
              )}
            >
              <span className="num text-mono-s">{shortDate(e.date)}</span>
              {e.delta > 0 ? "Burn went up" : "Burn went down"},{" "}
              <span className="num">
                {e.delta > 0 ? "+" : "−"}
                {fmt(Math.abs(e.delta))}/mo
              </span>
            </li>
          ))}
        </ul>
      ) : null}

      {showTable ? (
        <div className="max-h-[260px] overflow-y-auto rounded-button border border-subtle">
          <table className="w-full text-body-s">
            <caption className="sr-only">History data</caption>
            <thead className="sticky top-0 bg-inset text-overline text-tertiary uppercase">
              <tr>
                <th scope="col" className="px-3 py-2 text-left font-medium">
                  Date
                </th>
                <th scope="col" className="px-3 py-2 text-right font-medium">
                  Credits left
                </th>
                <th scope="col" className="px-3 py-2 text-right font-medium">
                  Burn / mo
                </th>
                <th scope="col" className="px-3 py-2 text-right font-medium">
                  Score
                </th>
              </tr>
            </thead>
            <tbody>
              {points.map((p) => (
                <tr key={p.date} className="border-t border-subtle">
                  <td className="px-3 py-1.5 num text-mono-s text-secondary">
                    {p.date}
                    {p.projected ? " (projected)" : ""}
                  </td>
                  <td className="px-3 text-right num text-mono-s text-primary">
                    {fmt(p.creditsRemainingCents, true)}
                  </td>
                  <td className="px-3 text-right num text-mono-s text-primary">
                    {isRange(p.burnMonthlyRange)
                      ? `${fmt(p.burnMonthlyRange.minCents)}–${fmt(p.burnMonthlyRange.maxCents)}`
                      : fmt(p.burnMonthlyCents)}
                  </td>
                  <td className="px-3 text-right num text-mono-s text-secondary">
                    {p.score ?? "—"}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}
    </section>
  );
}

export function HistoryScreen() {
  const [range, setRange] = useState<Range>("30d");
  const history = useHistory(range);
  const runway = useRunway();
  const h = history.data;

  const actual = h?.points.filter((p) => !p.projected) ?? [];
  const now = actual.at(-1);
  const first = actual[0];
  const peak = actual.reduce<Point | undefined>(
    (m, p) => (!m || p.burnMonthlyCents > m.burnMonthlyCents ? p : m),
    undefined,
  );

  return (
    <>
      <PageHeader
        title="History"
        description="Score, burn, credits runway and what you fixed."
        actions={<Segmented label="Range" options={RANGES} value={range} onChange={setRange} />}
      />

      {history.isPending ? (
        <Loading label="Loading history">
          <Skeleton className="h-[110px] w-full rounded-card" />
          <Skeleton className="h-[320px] w-full rounded-card" />
        </Loading>
      ) : history.isError || !h ? (
        <ErrorState
          what="your history"
          error={history.error}
          onRetry={() => void history.refetch()}
        />
      ) : (
        <>
          <div className="flex rounded-card border border-subtle bg-surface">
            <Stat
              label="Burn now"
              hint={
                peak && now && peak.burnMonthlyCents > now.burnMonthlyCents
                  ? "down from the peak"
                  : "the highest in this range"
              }
            >
              <MoneyRange
                cents={now?.burnMonthlyCents ?? 0}
                range={now?.burnMonthlyRange}
                className="text-primary"
              />
              <span className="pb-1 text-mono-m text-tertiary">/mo</span>
            </Stat>
            <Stat label="Peak" hint={peak ? shortDate(peak.date) : "—"}>
              <MoneyRange
                cents={peak?.burnMonthlyCents ?? 0}
                range={peak?.burnMonthlyRange}
                className="text-ember-text"
              />
              <span className="pb-1 text-mono-m text-tertiary">/mo</span>
            </Stat>
            <Stat
              label="Saved"
              hint={`${h.fixed.length} ${h.fixed.length === 1 ? "finding" : "findings"} fixed and verified`}
            >
              <MoneyRange
                cents={h.savedTotalCents}
                range={h.savedTotalRange}
                className="text-mint-text"
              />
              <span className="pb-1 text-mono-m text-tertiary">/mo</span>
            </Stat>
            <Stat
              label="Score"
              hint={
                first?.score != null
                  ? `was ${first.score} on ${shortDate(first.date)}`
                  : "out of 100"
              }
            >
              <span className="text-primary">{now?.score ?? "—"}</span>
              <span className="pb-1 text-mono-m text-tertiary">/100</span>
            </Stat>
          </div>

          <HistoryChart points={h.points} runOut={runway.data?.projectedRunOutOn ?? null} />
          {runway.data ? <RunwayBasis runway={runway.data} className="-mt-3" /> : null}

          <section
            aria-labelledby="fixed-heading"
            className="overflow-hidden rounded-card border border-subtle bg-surface"
          >
            <h2
              id="fixed-heading"
              className="flex items-center gap-2 px-4 py-3 text-label-m text-primary"
            >
              Fixed and verified{" "}
              <span className="num text-mono-s text-tertiary">({h.fixed.length})</span>
            </h2>
            {h.fixed.length === 0 ? (
              <p className="border-t border-subtle px-4 py-8 text-center text-body-s text-tertiary">
                Nothing fixed yet. Use “I fixed it, re-check” on a finding to count it here.
              </p>
            ) : (
              <table className="w-full text-body-s">
                <thead className="bg-inset text-overline text-tertiary uppercase">
                  <tr className="border-t border-subtle">
                    <th scope="col" className="w-24 px-4 py-2 text-left font-medium">
                      Date
                    </th>
                    <th scope="col" className="px-4 py-2 text-left font-medium">
                      Finding
                    </th>
                    <th scope="col" className="w-28 px-4 py-2 text-left font-medium">
                      Status
                    </th>
                    <th scope="col" className="w-32 px-4 py-2 text-right font-medium">
                      Saved / month
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {[...h.fixed]
                    .sort((a, b) => b.fixedAt.localeCompare(a.fixedAt))
                    .map((f) => (
                      <tr key={f.findingId} className="border-t border-subtle">
                        <td className="px-4 py-3 num text-mono-s text-secondary">
                          {shortDate(f.fixedAt)}
                        </td>
                        <td className="px-4">
                          <span className="flex items-center gap-2">
                            <span className="text-label-m text-primary">{f.title}</span>
                            <SeverityBadge severity={f.severity} />
                          </span>
                        </td>
                        <td className="px-4">
                          <span className="inline-flex items-center gap-1.5 rounded-badge bg-mint-soft py-[3px] pr-2 pl-[7px] text-label-s text-mint-text">
                            <span aria-hidden className="size-1.5 rounded-full bg-mint" />
                            Verified
                          </span>
                        </td>
                        <td className="px-4 text-right">
                          {f.savedMonthlyCents > 0 ? (
                            <MoneyRange
                              cents={f.savedMonthlyCents}
                              range={f.savedMonthlyRange}
                              className="text-mono-m text-mint-text"
                            />
                          ) : (
                            <span className="num text-mono-m text-tertiary">—</span>
                          )}
                        </td>
                      </tr>
                    ))}
                </tbody>
              </table>
            )}
          </section>
        </>
      )}
    </>
  );
}
