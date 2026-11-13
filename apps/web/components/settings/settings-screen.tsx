"use client";

import { Download, ExternalLink, Monitor, Moon, Plus, Sun, Trash2 } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useTheme } from "next-themes";
import { useId, useState, useSyncExternalStore } from "react";
import { CurrencyToggle } from "@/components/bc/currency-toggle";
import { PageHeader } from "@/components/bc/page-header";
import { ErrorState, Loading, Skeleton } from "@/components/bc/states";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogFooter, DialogTrigger } from "@/components/ui/dialog";
import { Switch } from "@/components/ui/switch";
import { toast } from "@/components/ui/toast";
import { ApiError, type Schemas } from "@/lib/api/client";
import {
  useDeleteAccount,
  useDeleteLink,
  useFindings,
  useFxRate,
  useLinks,
  useSettings,
  useUpdateSettings,
} from "@/lib/api/hooks";
import { maskAccountId, shortDate, timeAgo } from "@/lib/format";
import { formatMoney } from "@/lib/money";
import { cn } from "@/lib/utils";

type Settings = Schemas["Settings"];

const HOURS = Array.from({ length: 24 }, (_, h) => `${String(h).padStart(2, "0")}:00`);
const THRESHOLDS = [0, 100, 500, 1000, 2500];
const RUNWAY_PRESETS: { label: string; days: number[] }[] = [
  { label: "At 14 and 7 days", days: [14, 7] },
  { label: "At 30, 14 and 7 days", days: [30, 14, 7] },
  { label: "At 7 days", days: [7] },
  { label: "Off", days: [] },
];

const selectClass =
  "cursor-pointer rounded-button border border-subtle bg-inset px-2.5 py-1.5 font-mono text-mono-s text-primary outline-none hover:border-strong focus-visible:border-blue";

const STATUS: Record<Schemas["LinkStatus"], { label: string; dot: string }> = {
  connected: { label: "Connected", dot: "bg-mint" },
  pending: { label: "Waiting for AWS", dot: "bg-amber" },
  access_lost: { label: "Access removed", dot: "bg-red" },
  disconnected: { label: "Disconnected", dot: "bg-tertiary" },
};

// -------------------------------------------------------------------- accounts

function DisconnectDialog({ link }: { link: Schemas["Link"] }) {
  const [open, setOpen] = useState(false);
  const del = useDeleteLink();
  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button variant={link.status === "access_lost" ? "secondary" : "ghost"}>
          {link.status === "access_lost" ? "Remove" : "Disconnect"}
        </Button>
      </DialogTrigger>
      <DialogContent
        title={`Disconnect ${link.accountAlias ?? "this account"}?`}
        description="BurnCheck stops scanning and deletes this account's data. To remove our access in AWS, delete the CloudFormation stack too."
      >
        <ol className="flex list-decimal flex-col gap-1.5 pl-5 text-body-s text-secondary">
          <li>
            In AWS, open{" "}
            <span className="num text-mono-s text-primary">CloudFormation › Stacks</span>.
          </li>
          <li>
            Delete the stack that created{" "}
            <span className="num text-mono-s text-primary">{link.roleName}</span>.
          </li>
          <li>Come back and confirm below. We check that the role is gone.</li>
        </ol>
        <DialogFooter>
          <Button variant="ghost" onClick={() => setOpen(false)}>
            Cancel
          </Button>
          <Button
            variant="danger"
            disabled={del.isPending}
            onClick={() =>
              del.mutate(link.id, {
                onSuccess: () => {
                  setOpen(false);
                  toast.success("Account disconnected and its data deleted");
                },
                onError: (err) =>
                  toast.error(
                    err instanceof ApiError && err.status === 409
                      ? "The demo account can't be disconnected in preview mode."
                      : "Couldn't disconnect. Try again.",
                  ),
              })
            }
          >
            {del.isPending ? "Checking…" : "Disconnect and delete data"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

function Accounts() {
  const links = useLinks();
  const items = links.data?.items ?? [];
  return (
    <section
      aria-labelledby="accounts-heading"
      className="overflow-hidden rounded-card border border-subtle bg-surface"
    >
      <div className="flex items-center justify-between px-4 py-3">
        <h2 id="accounts-heading" className="flex items-center gap-2 text-label-m text-primary">
          AWS accounts <span className="num text-mono-s text-tertiary">({items.length} of 3)</span>
        </h2>
        {/* Connect AWS (/connect) is built in prompt 6. */}
        <Button variant="secondary" disabled title="Available once Connect AWS is built">
          <Plus aria-hidden strokeWidth={1.75} />
          Add account
        </Button>
      </div>
      {links.isPending ? (
        <Skeleton className="h-28 w-full rounded-none" />
      ) : links.isError ? (
        <p className="border-t border-subtle px-4 py-6 text-body-s text-red-text">
          Couldn&apos;t load accounts.
        </p>
      ) : (
        <table className="w-full text-body-s whitespace-nowrap">
          <thead className="bg-inset text-overline text-tertiary uppercase">
            <tr className="border-t border-subtle">
              <th scope="col" className="px-4 py-2 text-left font-medium">
                Account
              </th>
              <th
                scope="col"
                className="hidden px-4 py-2 text-left font-medium min-[1400px]:table-cell"
              >
                Role
              </th>
              <th scope="col" className="px-4 py-2 text-left font-medium">
                Status
              </th>
              <th scope="col" className="px-4 py-2 text-left font-medium">
                Last scan
              </th>
              <th scope="col" className="px-4 py-2" />
            </tr>
          </thead>
          <tbody>
            {items.map((l) => (
              <tr key={l.id} className="border-t border-subtle">
                <td className="px-4 py-3">
                  <span className="flex flex-col gap-px">
                    <span className="text-label-m text-primary">{l.accountAlias ?? "Pending"}</span>
                    <span className="num text-mono-s text-tertiary">
                      {maskAccountId(l.accountId)}
                    </span>
                  </span>
                </td>
                <td className="hidden px-4 num text-mono-s text-secondary min-[1400px]:table-cell">
                  {l.roleName}
                </td>
                <td className="px-4">
                  <span className="flex items-center gap-[7px] text-secondary">
                    <span
                      aria-hidden
                      className={cn("size-1.5 rounded-full", STATUS[l.status].dot)}
                    />
                    {STATUS[l.status].label}
                  </span>
                </td>
                <td className="px-4 text-tertiary">
                  {l.lastScanAt ? timeAgo(l.lastScanAt) : "never"}
                </td>
                <td className="px-4 text-right">
                  <DisconnectDialog link={l} />
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  );
}

// -------------------------------------------------------------------- alerts

function Row({
  title,
  desc,
  children,
  htmlFor,
}: {
  title: string;
  desc: string;
  children: React.ReactNode;
  htmlFor?: string;
}) {
  return (
    <div className="flex items-center gap-6 border-t border-subtle px-4 py-3.5">
      <div className="flex min-w-0 flex-1 flex-col gap-0.5">
        {htmlFor ? (
          <label htmlFor={htmlFor} className="text-label-m text-primary">
            {title}
          </label>
        ) : (
          <span className="text-label-m text-primary">{title}</span>
        )}
        <span className="text-body-s text-tertiary">{desc}</span>
      </div>
      {children}
    </div>
  );
}

function Alerts({ s, save }: { s: Settings; save: (p: Schemas["SettingsPatch"]) => void }) {
  const ids = {
    scan: useId(),
    qs: useId(),
    qe: useId(),
    push: useId(),
    email: useId(),
    digest: useId(),
    min: useId(),
    runway: useId(),
  };
  const runwayKey = JSON.stringify(s.alerts.runwayDays);
  const tz = s.timezone === "Asia/Kolkata" ? "IST" : s.timezone;
  return (
    <section
      aria-labelledby="alerts-heading"
      className="overflow-hidden rounded-card border border-subtle bg-surface"
    >
      <h2 id="alerts-heading" className="px-4 py-3 text-label-m text-primary">
        Alerts
      </h2>
      <Row
        title="Daily scan"
        desc="Runs once a day for every connected account."
        htmlFor={ids.scan}
      >
        <span className="flex items-center gap-2">
          <select
            id={ids.scan}
            value={s.scanTime}
            onChange={(e) => save({ scanTime: e.target.value })}
            className={selectClass}
          >
            {HOURS.map((h) => (
              <option key={h} value={h}>
                {h}
              </option>
            ))}
          </select>
          <span className="num text-mono-s text-tertiary">{tz}</span>
        </span>
      </Row>
      <Row title="Quiet hours" desc="No push notifications. Critical findings still come through.">
        {s.quietHours ? (
          <span className="flex items-center gap-2">
            <label htmlFor={ids.qs} className="sr-only">
              Quiet hours start
            </label>
            <select
              id={ids.qs}
              value={s.quietHours.start}
              onChange={(e) =>
                save({ quietHours: { start: e.target.value, end: s.quietHours!.end } })
              }
              className={selectClass}
            >
              {HOURS.map((h) => (
                <option key={h}>{h}</option>
              ))}
            </select>
            <span className="text-body-s text-tertiary">to</span>
            <label htmlFor={ids.qe} className="sr-only">
              Quiet hours end
            </label>
            <select
              id={ids.qe}
              value={s.quietHours.end}
              onChange={(e) =>
                save({ quietHours: { start: s.quietHours!.start, end: e.target.value } })
              }
              className={selectClass}
            >
              {HOURS.map((h) => (
                <option key={h}>{h}</option>
              ))}
            </select>
            <Button variant="ghost" onClick={() => save({ quietHours: null })}>
              Off
            </Button>
          </span>
        ) : (
          <Button
            variant="secondary"
            onClick={() => save({ quietHours: { start: "23:00", end: "07:00" } })}
          >
            Turn on
          </Button>
        )}
      </Row>
      <Row
        title="Push notifications"
        desc="New or worse findings only. Lock-screen text never names a resource."
        htmlFor={ids.push}
      >
        <Switch
          id={ids.push}
          checked={s.alerts.push}
          onCheckedChange={(v) => save({ alerts: { push: v } })}
        />
      </Row>
      <Row
        title="Email alerts"
        desc="Sent to the email on your Google account."
        htmlFor={ids.email}
      >
        <Switch
          id={ids.email}
          checked={s.alerts.email}
          onCheckedChange={(v) => save({ alerts: { email: v } })}
        />
      </Row>
      <Row
        title="Weekly digest"
        desc="What you fixed and how much you saved, every Monday."
        htmlFor={ids.digest}
      >
        <Switch
          id={ids.digest}
          checked={s.emailDigest === "weekly"}
          onCheckedChange={(v) => save({ emailDigest: v ? "weekly" : "off" })}
        />
      </Row>
      <Row
        title="Alert threshold"
        desc="Only alert for new costs at or above this amount per month."
        htmlFor={ids.min}
      >
        <select
          id={ids.min}
          value={s.alerts.minMonthlyCents}
          onChange={(e) => save({ alerts: { minMonthlyCents: Number(e.target.value) } })}
          className={selectClass}
        >
          {THRESHOLDS.map((c) => (
            <option key={c} value={c}>
              {c === 0 ? "Any amount" : `${formatMoney(c, "USD")}/mo`}
            </option>
          ))}
        </select>
      </Row>
      <Row
        title="Credits runway warnings"
        desc="Warn when credits will run out soon."
        htmlFor={ids.runway}
      >
        <select
          id={ids.runway}
          value={runwayKey}
          onChange={(e) => save({ alerts: { runwayDays: JSON.parse(e.target.value) as number[] } })}
          className={selectClass}
        >
          {RUNWAY_PRESETS.map((p) => (
            <option key={p.label} value={JSON.stringify(p.days)}>
              {p.label}
            </option>
          ))}
          {!RUNWAY_PRESETS.some((p) => JSON.stringify(p.days) === runwayKey) ? (
            <option value={runwayKey}>At {s.alerts.runwayDays.join(", ")} days</option>
          ) : null}
        </select>
      </Row>
    </section>
  );
}

// -------------------------------------------------------------------- side cards

const subscribeNoop = () => () => {};

function Appearance({ save }: { save: (p: Schemas["SettingsPatch"]) => void }) {
  const fx = useFxRate();
  const { theme, setTheme } = useTheme();
  const mounted = useSyncExternalStore(
    subscribeNoop,
    () => true,
    () => false,
  );
  const themes = [
    { id: "dark", label: "Dark", icon: Moon },
    { id: "light", label: "Light", icon: Sun },
    { id: "system", label: "System", icon: Monitor },
  ] as const;
  return (
    <section
      aria-labelledby="currency-heading"
      className="flex flex-col gap-3 rounded-card border border-subtle bg-surface p-[18px]"
    >
      <h2 id="currency-heading" className="text-overline text-tertiary uppercase">
        Display currency
      </h2>
      <div className="flex items-center justify-between">
        <span className="text-label-m text-primary">Show amounts in</span>
        <CurrencyToggle onChange={(c) => save({ displayCurrency: c })} />
      </div>
      <p className="text-body-s text-secondary">
        AWS bills credits in USD, so USD is the default. INR uses the daily reference rate and is an
        estimate.
      </p>
      {fx.data ? (
        <p className="num text-mono-s text-tertiary">
          1 USD = ₹{fx.data.rate.toFixed(2)} · updated {shortDate(fx.data.date)}
          {fx.data.stale ? " · last good rate" : ""}
        </p>
      ) : null}
      <div className="mt-1 flex items-center justify-between border-t border-subtle pt-3">
        <span className="text-label-m text-primary">Theme</span>
        <div
          role="radiogroup"
          aria-label="Theme"
          className="inline-flex gap-0.5 rounded-button border border-subtle bg-inset p-0.5"
        >
          {themes.map((t) => (
            <button
              key={t.id}
              type="button"
              role="radio"
              aria-checked={mounted && theme === t.id}
              aria-label={t.label}
              title={t.label}
              onClick={() => {
                setTheme(t.id);
                save({ theme: t.id });
              }}
              className={cn(
                "cursor-pointer rounded-badge border p-1.5",
                mounted && theme === t.id
                  ? "border-strong bg-raised text-primary"
                  : "border-transparent text-tertiary hover:text-secondary",
              )}
            >
              <t.icon aria-hidden size={14} strokeWidth={1.75} />
            </button>
          ))}
        </div>
      </div>
    </section>
  );
}

function Access() {
  const links = useLinks();
  const sha = links.data?.items[0]?.templateSha256;
  return (
    <section
      aria-labelledby="access-heading"
      className="flex flex-col rounded-card border border-subtle bg-surface px-[18px] py-3"
    >
      <h2 id="access-heading" className="pb-1 text-overline text-tertiary uppercase">
        Access
      </h2>
      <dl>
        {/* The action count is read from the template at build time (prompt 8), never hardcoded. */}
        {[
          ["Permissions", "Read-only list and describe"],
          ["Session length", "15 minutes"],
          ["Template SHA-256", sha ? `${sha.slice(0, 4)}…${sha.slice(-4)}` : "—"],
        ].map(([k, v], i) => (
          <div key={k} className="flex justify-between gap-4 border-b border-subtle py-2">
            <dt className="text-body-s text-tertiary">{k}</dt>
            <dd
              className={cn("text-right text-body-s text-primary", i === 2 && "num text-mono-s")}
              title={i === 2 ? sha : undefined}
            >
              {v}
            </dd>
          </div>
        ))}
      </dl>
      <Link
        href="/#security"
        className="flex items-center gap-1.5 pt-2.5 text-body-s text-blue-text hover:underline"
      >
        <ExternalLink aria-hidden size={14} strokeWidth={1.75} />
        What BurnCheck can see
      </Link>
    </section>
  );
}

function YourData({ s }: { s: Settings }) {
  const router = useRouter();
  const findings = useFindings({});
  const del = useDeleteAccount();
  const [confirm, setConfirm] = useState("");
  const confirmId = useId();

  function exportData() {
    const data = {
      exportedAt: new Date().toISOString(),
      settings: s,
      findings: findings.data?.items ?? [],
    };
    const url = URL.createObjectURL(
      new Blob([JSON.stringify(data, null, 2)], { type: "application/json" }),
    );
    const a = document.createElement("a");
    a.href = url;
    a.download = "burncheck-my-data.json";
    a.click();
    URL.revokeObjectURL(url);
  }

  return (
    <section
      aria-labelledby="data-heading"
      className="flex flex-col gap-3 rounded-card border border-subtle bg-surface p-[18px]"
    >
      <h2 id="data-heading" className="text-overline text-tertiary uppercase">
        Your data
      </h2>
      <p className="text-body-s text-secondary">
        Detailed findings are deleted after 30 days. Daily summaries are kept for 12 months.
      </p>
      <Button variant="secondary" onClick={exportData}>
        <Download aria-hidden strokeWidth={1.75} />
        Export my data
      </Button>
      <p className="border-t border-subtle pt-3 text-body-s text-tertiary">
        Deleting your account removes every link, report, chat and device token. Delete each
        CloudFormation stack to remove the role from AWS.
      </p>
      <Dialog onOpenChange={() => setConfirm("")}>
        <DialogTrigger asChild>
          <Button variant="danger">
            <Trash2 aria-hidden strokeWidth={1.75} />
            Delete account and all data
          </Button>
        </DialogTrigger>
        <DialogContent
          title="Delete your BurnCheck account?"
          description="This can't be undone. Your AWS accounts are not touched."
        >
          <label htmlFor={confirmId} className="text-label-m text-primary">
            Type <span className="num text-mono-s">delete</span> to confirm
          </label>
          <input
            id={confirmId}
            value={confirm}
            onChange={(e) => setConfirm(e.target.value)}
            autoComplete="off"
            className="rounded-button border border-strong bg-inset px-3 py-2 text-body-m text-primary outline-none focus:border-blue"
          />
          <DialogFooter>
            <Button
              variant="danger"
              disabled={confirm.trim().toLowerCase() !== "delete" || del.isPending}
              onClick={() =>
                del.mutate(undefined, {
                  onSuccess: () => {
                    toast.success("Your account and data were deleted");
                    router.push("/");
                  },
                  onError: () => toast.error("Couldn't delete. Try again."),
                })
              }
            >
              {del.isPending ? "Deleting…" : "Delete everything"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </section>
  );
}

export function SettingsScreen() {
  const settings = useSettings();
  const update = useUpdateSettings();

  function save(patch: Schemas["SettingsPatch"]) {
    update.mutate(patch, {
      onSuccess: () => toast.success("Saved"),
      onError: () => toast.error("Couldn't save that setting."),
    });
  }

  return (
    <>
      <PageHeader title="Settings" description="AWS accounts, alerts and your data." />
      {settings.isPending ? (
        <Loading label="Loading settings">
          <Skeleton className="h-[480px] w-full rounded-card" />
        </Loading>
      ) : settings.isError ? (
        <ErrorState
          what="your settings"
          error={settings.error}
          onRetry={() => void settings.refetch()}
        />
      ) : (
        <div className="flex items-start gap-5">
          <div className="flex min-w-0 flex-1 flex-col gap-5">
            <Accounts />
            <Alerts s={settings.data} save={save} />
          </div>
          <aside className="flex w-[340px] shrink-0 flex-col gap-4">
            <Appearance save={save} />
            <Access />
            <YourData s={settings.data} />
          </aside>
        </div>
      )}
    </>
  );
}
