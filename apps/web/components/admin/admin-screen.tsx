"use client";

import { ShieldAlert, ShieldCheck } from "lucide-react";
import { Money } from "@/components/bc/money";
import { PageHeader } from "@/components/bc/page-header";
import { ErrorState, Loading, Skeleton } from "@/components/bc/states";
import { Button } from "@/components/ui/button";
import { toast } from "@/components/ui/toast";
import { ApiError, type Schemas } from "@/lib/api/client";
import {
  useAdminOverview,
  useAdminUsers,
  useMe,
  useUpdateWrongReport,
  useWrongReports,
} from "@/lib/api/hooks";
import { shortDate, timeAgo } from "@/lib/format";
import { formatMoney } from "@/lib/money";
import { cn } from "@/lib/utils";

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
      <span className="flex items-end gap-1.5 num text-mono-l text-primary">{children}</span>
      <div className="text-body-s text-secondary">{hint}</div>
    </section>
  );
}

function Card({
  title,
  count,
  aside,
  children,
}: {
  title: string;
  count?: number;
  aside?: React.ReactNode;
  children: React.ReactNode;
}) {
  const id = `admin-${title.toLowerCase().replace(/\W+/g, "-")}`;
  return (
    <section
      aria-labelledby={id}
      className="overflow-hidden rounded-card border border-subtle bg-surface"
    >
      <div className="flex items-center justify-between px-4 py-3">
        <h2 id={id} className="flex items-center gap-2 text-label-m text-primary">
          {title}
          {count !== undefined ? (
            <span className="num text-mono-s text-tertiary">({count})</span>
          ) : null}
        </h2>
        {aside ? <span className="text-body-s text-tertiary">{aside}</span> : null}
      </div>
      {children}
    </section>
  );
}

const th = "px-4 py-2 text-left font-medium";

function WrongReports() {
  const reports = useWrongReports(true);
  const update = useUpdateWrongReport();
  const open = reports.data?.items.filter((r) => r.status === "open") ?? [];
  return (
    <Card title="Wrong finding reports" count={open.length} aside="Review queue">
      {open.length === 0 ? (
        <p className="border-t border-subtle px-4 py-6 text-center text-body-s text-tertiary">
          Nothing to review.
        </p>
      ) : (
        <table className="w-full text-body-s">
          <thead className="bg-inset text-overline text-tertiary uppercase">
            <tr className="border-t border-subtle">
              <th scope="col" className={cn(th, "w-20")}>
                Date
              </th>
              <th scope="col" className={th}>
                Check
              </th>
              <th scope="col" className={cn(th, "w-32")}>
                Region
              </th>
              <th scope="col" className={th}>
                Note
              </th>
              <th scope="col" className="px-4 py-2" />
            </tr>
          </thead>
          <tbody>
            {open.map((r) => (
              <tr key={r.id} className="border-t border-subtle align-top">
                <td className="px-4 py-3 num text-mono-s text-tertiary">
                  {shortDate(r.createdAt)}
                </td>
                <td className="px-4 py-3 num text-mono-s text-primary">{r.checkId}</td>
                <td className="px-4 py-3 num text-mono-s text-secondary">{r.region ?? "global"}</td>
                {/* User-written note: rendered as text only. */}
                <td className="px-4 py-3 text-secondary">
                  {r.note ?? <span className="text-tertiary">No note</span>}
                </td>
                <td className="px-4 py-2">
                  <span className="flex justify-end gap-2">
                    {(["rejected", "accepted"] as const).map((status) => (
                      <Button
                        key={status}
                        variant={status === "accepted" ? "secondary" : "ghost"}
                        disabled={update.isPending}
                        onClick={() =>
                          update.mutate(
                            { id: r.id, status },
                            {
                              onSuccess: () =>
                                toast.success(
                                  status === "accepted"
                                    ? "Accepted. The check needs a fix."
                                    : "Dismissed",
                                ),
                              onError: () => toast.error("Couldn't update the report."),
                            },
                          )
                        }
                      >
                        {status === "accepted" ? "Accept" : "Dismiss"}
                      </Button>
                    ))}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </Card>
  );
}

function Users() {
  const users = useAdminUsers(true);
  const items = users.data?.items ?? [];
  return (
    <Card title="Users" count={items.length}>
      <table className="w-full text-body-s">
        <thead className="bg-inset text-overline text-tertiary uppercase">
          <tr className="border-t border-subtle">
            <th scope="col" className={th}>
              Email
            </th>
            <th scope="col" className={th}>
              Linked accounts
            </th>
            <th scope="col" className={cn(th, "w-32")}>
              Joined
            </th>
            <th scope="col" className={cn(th, "w-32")}>
              Last active
            </th>
          </tr>
        </thead>
        <tbody>
          {items.map((u) => (
            <tr key={u.uid} className="border-t border-subtle">
              <td className="px-4 py-2.5 text-primary">{u.email}</td>
              <td className="px-4 text-secondary">
                {u.links.length === 0
                  ? "—"
                  : u.links.map((l) => (
                      <span key={l.id} className="mr-3 inline-flex items-center gap-1.5">
                        <span
                          aria-hidden
                          className={cn(
                            "size-1.5 rounded-full",
                            l.status === "connected"
                              ? "bg-mint"
                              : l.status === "access_lost"
                                ? "bg-red"
                                : "bg-amber",
                          )}
                        />
                        <span className="num text-mono-s">{l.accountAlias ?? "pending"}</span>
                      </span>
                    ))}
              </td>
              <td className="px-4 text-tertiary">{shortDate(u.createdAt)}</td>
              <td className="px-4 text-tertiary">
                {u.lastActiveAt ? timeAgo(u.lastActiveAt) : "never"}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </Card>
  );
}

function Dashboard({ o }: { o: Schemas["AdminOverview"] }) {
  const today = o.aiSpend.at(-1);
  const failures = o.scanFailures.reduce((t, f) => t + f.count, 0);
  const maxSpend = Math.max(1, ...o.aiSpend.map((d) => Math.max(d.spendCents, d.capCents)));
  const fallbackPct = today ? Math.round(today.fallbackRate * 100) : 0;
  const ks = o.killSwitch;
  const armed = !ks.softEnabled && !ks.hardAttached;

  return (
    <>
      <div className="flex rounded-card border border-subtle bg-surface">
        <Stat label="Users" hint="with a BurnCheck account">
          {o.userCount}
        </Stat>
        <Stat label="Linked accounts" hint="across all users">
          {o.linkCount}
        </Stat>
        <Stat
          label="Scan failures"
          hint={
            <span className={failures > 0 ? "text-ember-text" : undefined}>
              last 7 days, by check and region
            </span>
          }
        >
          {failures}
        </Stat>
        <Stat
          label="AI spend today"
          hint={
            today ? (
              <span className="flex h-1 w-full max-w-[200px] overflow-hidden rounded-pill bg-inset">
                <span
                  className={cn(
                    "block h-1 rounded-pill",
                    today.spendCents >= today.capCents
                      ? "bg-red"
                      : today.spendCents * 5 >= today.capCents * 4
                        ? "bg-amber"
                        : "bg-mint",
                  )}
                  style={{
                    width: `${Math.min(100, Math.round((today.spendCents * 100) / today.capCents))}%`,
                  }}
                />
              </span>
            ) : null
          }
        >
          {today ? (
            <>
              <Money cents={today.spendCents} balance />
              <span className="pb-1 text-mono-m text-tertiary">
                of <Money cents={today.capCents} balance />
              </span>
            </>
          ) : (
            "—"
          )}
        </Stat>
      </div>

      <div className="flex items-start gap-5">
        <div className="flex min-w-0 flex-1 flex-col gap-5">
          <Card title="Scan failures" count={o.scanFailures.length} aside="Last 7 days">
            <table className="w-full text-body-s">
              <thead className="bg-inset text-overline text-tertiary uppercase">
                <tr className="border-t border-subtle">
                  <th scope="col" className={th}>
                    Check
                  </th>
                  <th scope="col" className={cn(th, "w-40")}>
                    Region
                  </th>
                  <th scope="col" className={cn(th, "w-20 text-right")}>
                    Count
                  </th>
                  <th scope="col" className={cn(th, "w-32")}>
                    Last
                  </th>
                </tr>
              </thead>
              <tbody>
                {o.scanFailures.map((f) => (
                  <tr key={`${f.checkId}-${f.region}`} className="border-t border-subtle">
                    <td className="px-4 py-3 num text-mono-s text-primary">{f.checkId}</td>
                    <td className="px-4 num text-mono-s text-secondary">{f.region ?? "global"}</td>
                    <td className="px-4 text-right num text-mono-s text-primary">{f.count}</td>
                    <td className="px-4 text-tertiary">{timeAgo(f.lastAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </Card>
          <WrongReports />
          <Users />
        </div>

        <aside className="flex w-[340px] shrink-0 flex-col gap-4">
          <section
            aria-labelledby="ai-heading"
            className="flex flex-col gap-3 rounded-card border border-subtle bg-surface p-[18px]"
          >
            <h2 id="ai-heading" className="text-label-m text-primary">
              AI providers today
            </h2>
            {[
              { name: "Groq", role: "primary", pct: 100 - fallbackPct, bar: "bg-mint" },
              { name: "Bedrock Nova Lite", role: "fallback", pct: fallbackPct, bar: "bg-amber" },
            ].map((p) => (
              <div key={p.name} className="flex flex-col gap-1.5">
                <span className="flex items-center justify-between text-body-s">
                  <span className="text-primary">
                    {p.name} <span className="num text-mono-s text-tertiary">{p.role}</span>
                  </span>
                  <span className="num text-mono-s text-primary">{p.pct}%</span>
                </span>
                <span className="h-1 w-full overflow-hidden rounded-pill bg-inset">
                  <span
                    className={cn("block h-1 rounded-pill", p.bar)}
                    style={{ width: `${p.pct}%` }}
                  />
                </span>
              </div>
            ))}
            <div className="mt-1 flex flex-col gap-1.5 border-t border-subtle pt-3">
              <p className="flex items-center justify-between text-body-s text-tertiary">
                AI spend, last 14 days{" "}
                <span className="num text-mono-s">
                  cap <Money cents={today?.capCents ?? 0} balance />
                  /day
                </span>
              </p>
              <div
                className="flex h-12 items-end gap-[3px]"
                role="img"
                aria-label={`AI spend per day for 14 days, highest ${Math.max(...o.aiSpend.map((d) => d.spendCents))} cents`}
              >
                {o.aiSpend.map((d) => (
                  <span
                    key={d.date}
                    title={`${shortDate(d.date)}: ${formatMoney(d.spendCents, "USD", undefined, { balance: true })}`}
                    className={cn(
                      "flex-1 rounded-t-[2px]",
                      d.spendCents >= d.capCents ? "bg-red" : "bg-blue",
                    )}
                    style={{
                      height: `${Math.max(4, Math.round((d.spendCents * 48) / maxSpend))}px`,
                    }}
                  />
                ))}
              </div>
            </div>
          </section>

          <section
            aria-labelledby="kill-heading"
            className="flex flex-col gap-2.5 rounded-card border border-subtle bg-surface p-[18px]"
          >
            <div className="flex items-center justify-between">
              <h2 id="kill-heading" className="text-label-m text-primary">
                Kill switch
              </h2>
              <span
                className={cn(
                  "flex items-center gap-1.5 text-body-s",
                  armed ? "text-secondary" : "text-red-text",
                )}
              >
                <span
                  aria-hidden
                  className={cn("size-1.5 rounded-full", armed ? "bg-mint" : "bg-red")}
                />
                {armed ? "Armed, not triggered" : "Triggered"}
              </span>
            </div>
            <dl className="text-body-s">
              <div className="flex justify-between border-b border-subtle py-1.5">
                <dt className="text-tertiary">Soft (SSM parameter)</dt>
                <dd className={ks.softEnabled ? "text-red-text" : "text-primary"}>
                  {ks.softEnabled ? "On: scans blocked" : "Off"}
                </dd>
              </div>
              <div className="flex justify-between border-b border-subtle py-1.5">
                <dt className="text-tertiary">Hard (deny-all policy)</dt>
                <dd className={ks.hardAttached ? "text-red-text" : "text-primary"}>
                  {ks.hardAttached ? "Attached" : "Detached"}
                </dd>
              </div>
              <div className="flex justify-between py-1.5">
                <dt className="text-tertiary">Changed</dt>
                <dd className="text-primary">{timeAgo(ks.updatedAt)}</dd>
              </div>
            </dl>
            {/* Triggering is a runbook step, not a button (DECISIONS #10). */}
            <p className="flex gap-2 rounded-button bg-inset px-3 py-2 text-body-s text-secondary">
              <ShieldAlert
                aria-hidden
                size={16}
                strokeWidth={1.75}
                className="mt-0.5 shrink-0 text-amber-text"
              />
              To cut every link at once, follow the kill switch steps in the runbook. It is not
              triggered from the web.
            </p>
          </section>
        </aside>
      </div>
    </>
  );
}

export function AdminScreen() {
  const me = useMe();
  const isAdmin = me.data?.isAdmin === true;
  const overview = useAdminOverview(isAdmin);

  if (me.isPending) {
    return (
      <Loading label="Loading admin">
        <Skeleton className="h-[110px] w-full rounded-card" />
      </Loading>
    );
  }
  // UI flag only: the API enforces the admin claim and returns 404 to everyone else.
  if (!isAdmin) {
    return <ErrorState what="this page" error={new ApiError(404, { title: "Not found" })} />;
  }

  return (
    <>
      <PageHeader
        title="Admin"
        description="Visible only to accounts with the admin claim."
        actions={
          <span className="flex items-center gap-1.5 text-body-s text-secondary">
            <ShieldCheck aria-hidden size={14} strokeWidth={1.75} className="text-mint" />
            {overview.data && !overview.data.killSwitch.softEnabled
              ? "Scanning normally"
              : "Checking"}
          </span>
        }
      />
      {overview.isPending ? (
        <Loading label="Loading admin overview">
          <Skeleton className="h-[110px] w-full rounded-card" />
          <Skeleton className="h-[360px] w-full rounded-card" />
        </Loading>
      ) : overview.isError ? (
        <ErrorState
          what="the admin overview"
          error={overview.error}
          onRetry={() => void overview.refetch()}
        />
      ) : (
        <Dashboard o={overview.data} />
      )}
    </>
  );
}
