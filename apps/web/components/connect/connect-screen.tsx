"use client";

import {
  ArrowRight,
  Check,
  CircleCheck,
  Copy,
  ExternalLink,
  FileJson,
  LoaderCircle,
  X,
} from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, useId, useRef, useState } from "react";
import { ErrorState, Skeleton } from "@/components/bc/states";
import { OnboardingShell } from "@/components/onboarding/onboarding-shell";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogFooter, DialogTrigger } from "@/components/ui/dialog";
import permissions from "@/content/permissions.json";
import { ApiError, type Schemas } from "@/lib/api/client";
import {
  connectTiming,
  useCreateLink,
  useLink,
  useLinks,
  useStartScan,
  useVerifyLink,
} from "@/lib/api/hooks";
import { useAuth } from "@/lib/auth/store";
import { copyText } from "@/lib/clipboard";
import { maskAccountId } from "@/lib/format";
import policy from "@/lib/generated/readonly-policy.json";
import { cn } from "@/lib/utils";
import { safeConsoleUrl } from "@/lib/validation";
import { z } from "@/lib/zod";

type Link = Schemas["Link"];

const accountIdSchema = z
  .string()
  .trim()
  .regex(/^\d{12}$/, "An AWS account ID is exactly 12 digits.");

/** "bc_9Kx2Qm…4T" style: enough to recognise, not enough to read over a shoulder. */
export function maskExternalId(id: string): string {
  return id.length <= 12 ? id : `${id.slice(0, 7)}…${id.slice(-4)}`;
}

const sha = `${policy.sha256.slice(0, 4)}…${policy.sha256.slice(-4)}`;

// -------------------------------------------------------------------- right column

function CanAndCannot() {
  return (
    <section
      aria-label="What this role can and can't do"
      className="flex flex-col rounded-card border border-subtle bg-surface p-5"
    >
      <h2 className="text-overline text-tertiary uppercase">This role can</h2>
      <ul className="mt-3 flex flex-col gap-3">
        {[
          "List and describe resources in every region",
          "Read billing setup and credits remaining",
          "See IAM users, MFA status and key age",
        ].map((t) => (
          <li key={t} className="flex items-center gap-2.5 text-body-m text-primary">
            <Check aria-hidden size={14} strokeWidth={2} className="shrink-0 text-mint" />
            {t}
          </li>
        ))}
      </ul>
      <h2 className="mt-5 border-t border-subtle pt-4 text-overline text-tertiary uppercase">
        This role can never
      </h2>
      <ul className="mt-3 flex flex-col gap-3">
        {permissions.never.map((t) => (
          <li key={t} className="flex items-center gap-2.5 text-body-m text-primary">
            <X aria-hidden size={14} strokeWidth={2} className="shrink-0 text-red" />
            {t}
          </li>
        ))}
      </ul>
      <details className="group mt-5 border-t border-subtle pt-4">
        <summary className="cursor-pointer text-label-m text-blue-text hover:underline">
          See all {policy.count} permissions in plain English
        </summary>
        <div className="mt-3 flex flex-col gap-4">
          {permissions.groups.map((g) => (
            <div key={g.id} className="flex flex-col gap-1.5">
              <h3 className="text-label-s text-secondary">{g.title}</h3>
              <ul className="flex flex-col gap-1">
                {Object.entries(g.actions).map(([action, meaning]) => (
                  <li key={action} className="flex flex-col text-body-s">
                    <span className="text-primary">{meaning}</span>
                    <span className="num text-mono-s text-tertiary">{action}</span>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>
      </details>
    </section>
  );
}

function PolicyJsonDialog() {
  const json = JSON.stringify(policy.policyDocument, null, 2);
  return (
    <Dialog>
      <DialogTrigger asChild>
        <button
          type="button"
          className="flex cursor-pointer items-center gap-1.5 self-start text-body-s text-blue-text hover:underline"
        >
          <FileJson aria-hidden size={14} strokeWidth={1.75} />
          Read the full policy JSON
        </button>
      </DialogTrigger>
      <DialogContent
        title="Read-only policy"
        description={`Generated from the CloudFormation template (SHA-256 ${sha}). These ${policy.count} actions are everything BurnCheck can do.`}
        className="w-[min(640px,calc(100vw-32px))]"
      >
        <pre className="max-h-[50vh] overflow-auto rounded-button-l border border-subtle bg-inset p-3.5 font-mono text-mono-s text-primary">
          <code>{json}</code>
        </pre>
        <DialogFooter>
          <Button variant="secondary" onClick={() => void copyText(json, "Policy JSON")}>
            <Copy aria-hidden strokeWidth={1.75} />
            Copy policy JSON
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

function PolicyFacts() {
  const rows: [string, string, boolean?][] = [
    ["Policy", `${policy.count} read-only actions`],
    ["Session length", "15 minutes"],
    ["Visible in", "Your CloudTrail"],
    ["To revoke", "Delete the stack"],
    ["Template SHA-256", sha, true],
  ];
  return (
    <section
      aria-label="Policy details"
      className="rounded-card border border-subtle bg-surface px-5 py-2"
    >
      <dl>
        {rows.map(([k, v, mono]) => (
          <div
            key={k}
            className="flex justify-between gap-4 border-subtle py-2.5 not-last:border-b"
          >
            <dt className="text-body-s text-tertiary">{k}</dt>
            <dd
              className={cn("text-right text-primary", mono ? "num text-mono-s" : "text-body-s")}
              title={mono ? policy.sha256 : undefined}
            >
              {v}
            </dd>
          </div>
        ))}
      </dl>
    </section>
  );
}

// -------------------------------------------------------------------- left column

function Step({ n, title, children }: { n: number; title: string; children?: React.ReactNode }) {
  return (
    <li className="flex gap-3.5 border-subtle py-5 not-last:border-b first:pt-0 last:pb-0">
      <span className="flex size-[22px] shrink-0 items-center justify-center rounded-badge border border-subtle bg-raised num text-mono-s text-secondary">
        {n}
      </span>
      <div className="flex min-w-0 flex-1 flex-col gap-2">
        <h3 className="text-label-m text-primary">{title}</h3>
        {children}
      </div>
    </li>
  );
}

function WaitingCard({ link, email }: { link: Link; email: string | null }) {
  const connected = link.status === "connected";
  return (
    <section
      aria-labelledby="waiting-heading"
      className="overflow-hidden rounded-card border border-subtle bg-surface"
    >
      <div className="flex items-center justify-between border-b border-subtle px-4 py-3">
        <h2
          id="waiting-heading"
          className="flex items-center gap-2 text-label-m text-primary"
          aria-live="polite"
        >
          {connected ? (
            <CircleCheck aria-hidden size={16} strokeWidth={2} className="text-mint" />
          ) : (
            <LoaderCircle
              aria-hidden
              size={16}
              strokeWidth={2}
              className="animate-spin text-ember"
            />
          )}
          {connected ? "Connected" : "Waiting for AWS"}
        </h2>
        {!connected ? (
          <span className="num text-mono-s text-tertiary">
            checking every {connectTiming.pollMs / 1000} s
          </span>
        ) : null}
      </div>
      <dl className="grid grid-cols-[100px_1fr] gap-x-4 gap-y-1.5 px-4 py-3.5 font-mono text-mono-s">
        <dt className="text-tertiary">stack</dt>
        <dd className="text-primary">{link.roleName}</dd>
        <dt className="text-tertiary">status</dt>
        <dd className={connected ? "text-mint-text" : "text-amber-text"}>
          {connected ? "CONNECTED" : "WAITING_FOR_STACK"}
        </dd>
        <dt className="text-tertiary">linked to</dt>
        <dd className="text-primary">{email ?? "your BurnCheck account"}</dd>
        <dt className="text-tertiary">external id</dt>
        <dd className="flex items-center gap-2 text-primary">
          {maskExternalId(link.externalId)}{" "}
          <span className="text-tertiary">(set by BurnCheck)</span>
          <button
            type="button"
            aria-label="Copy external ID"
            onClick={() => void copyText(link.externalId, "External ID")}
            className="cursor-pointer rounded-badge p-1 text-tertiary hover:bg-raised hover:text-primary"
          >
            <Copy aria-hidden size={12} strokeWidth={1.75} />
          </button>
        </dd>
      </dl>
    </section>
  );
}

function ManualVerify({ link, prominent }: { link: Link; prominent: boolean }) {
  const [open, setOpen] = useState(false);
  const [value, setValue] = useState("");
  const [error, setError] = useState<string | null>(null);
  const verify = useVerifyLink(link.id);
  const inputId = useId();
  const errorId = useId();

  function submit(e: React.FormEvent) {
    e.preventDefault();
    const parsed = accountIdSchema.safeParse(value);
    if (!parsed.success) {
      setError(parsed.error.issues[0]?.message ?? "Invalid account ID");
      return;
    }
    setError(null);
    verify.mutate(parsed.data, {
      onError: (err) =>
        setError(
          err instanceof ApiError && err.status === 429
            ? "Too many tries. Wait an hour, then try again."
            : // One message for every failure (SPEC loophole 16).
              "We couldn't connect to that account. Check the ID, and that the stack shows CREATE_COMPLETE.",
        ),
    });
  }

  if (!open) {
    return (
      <p
        className={cn(
          "text-body-s",
          prominent
            ? "rounded-button border border-amber-soft bg-amber-soft px-3 py-2 text-amber-text"
            : "text-tertiary",
        )}
      >
        {prominent ? "Still waiting after 2 minutes? " : "Not connecting after 2 minutes? "}
        <button
          type="button"
          onClick={() => setOpen(true)}
          className="cursor-pointer text-blue-text hover:underline"
        >
          Paste your 12-digit account ID instead
        </button>
      </p>
    );
  }

  return (
    <form
      onSubmit={submit}
      noValidate
      className="flex flex-col gap-2 rounded-card border border-subtle bg-surface p-4"
    >
      <label htmlFor={inputId} className="text-label-m text-primary">
        Your 12-digit AWS account ID
      </label>
      <p className="text-body-s text-tertiary">
        Top-right menu in the AWS console. We check it by assuming the role.
      </p>
      <div className="flex gap-2">
        <input
          id={inputId}
          inputMode="numeric"
          autoComplete="off"
          maxLength={14}
          value={value}
          onChange={(e) => setValue(e.target.value.replace(/[\s-]/g, ""))}
          placeholder="123456789012"
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? errorId : undefined}
          className="w-[220px] rounded-button border border-strong bg-inset px-3 py-2 font-mono text-mono-m text-primary outline-none focus:border-blue aria-invalid:border-red"
        />
        <Button type="submit" variant="primary" disabled={verify.isPending}>
          {verify.isPending ? "Checking…" : "Connect"}
        </Button>
      </div>
      {verify.isPending ? (
        <p className="text-body-s text-tertiary">
          This can take up to 30 seconds while AWS sets up the role.
        </p>
      ) : null}
      {error ? (
        <p id={errorId} role="alert" className="text-body-s text-red-text">
          {error}
        </p>
      ) : null}
    </form>
  );
}

function ConnectedPanel({ link }: { link: Link }) {
  const router = useRouter();
  const startScan = useStartScan();
  const started = useRef(false);

  // SPEC flow: once connected, the first scan starts by itself.
  useEffect(() => {
    if (started.current) return;
    started.current = true;
    startScan.mutate(link.id, {
      onSuccess: (scan) => router.push(`/connect/scan?id=${scan.id}`),
    });
  }, [link.id, router, startScan]);

  return (
    <div
      role="status"
      className="flex flex-col gap-2 rounded-card border border-mint-border bg-mint-soft p-4"
    >
      <p className="flex items-center gap-2 text-label-m text-mint-text">
        <CircleCheck aria-hidden size={16} strokeWidth={2} />
        Connected to {link.accountAlias ?? "your account"}{" "}
        <span className="num text-mono-s">({maskAccountId(link.accountId)})</span>
      </p>
      <p className="text-body-s text-secondary">
        {startScan.isError ? "Couldn't start the first scan." : "Starting your first scan…"} Not
        your account? Delete the stack in AWS and tell us.
      </p>
      {startScan.isError ? (
        <Button
          variant="primary"
          className="self-start"
          onClick={() =>
            startScan.mutate(link.id, { onSuccess: (s) => router.push(`/connect/scan?id=${s.id}`) })
          }
        >
          Start first scan
          <ArrowRight aria-hidden strokeWidth={1.75} />
        </Button>
      ) : null}
    </div>
  );
}

// -------------------------------------------------------------------- screen

/** Reuse a pending link if there is one, otherwise create one (once). */
function usePendingLink() {
  const links = useLinks();
  const create = useCreateLink();
  const [createdId, setCreatedId] = useState<string | null>(null);
  const requested = useRef(false);
  const existing = links.data?.items.find((l) => l.status === "pending");

  useEffect(() => {
    if (!links.data || existing || requested.current) return;
    requested.current = true;
    create.mutate("personal", { onSuccess: (l) => setCreatedId(l.id) });
  }, [links.data, existing, create]);

  return {
    id: existing?.id ?? createdId,
    error: links.error ?? create.error,
    limitReached: create.error instanceof ApiError && create.error.status === 409,
  };
}

export function ConnectScreen({ guide }: { guide?: React.ReactNode }) {
  const email = useAuth((s) => s.user?.email ?? null);
  const pending = usePendingLink();
  const link = useLink(pending.id);
  const [prominentFallback, setProminentFallback] = useState(false);

  useEffect(() => {
    const t = setTimeout(() => setProminentFallback(true), connectTiming.fallbackAfterMs);
    return () => clearTimeout(t);
  }, []);

  const l = link.data;
  const quickCreate = l ? safeConsoleUrl(l.quickCreateUrl) : null;

  return (
    <OnboardingShell step={2}>
      <div className="flex min-w-0 flex-1 flex-col gap-6">
        <header className="flex flex-col gap-2">
          <h1 className="text-heading-l text-primary">Give BurnCheck read-only access</h1>
          <p className="text-body-m text-secondary">
            AWS creates a role in your account that lets BurnCheck list what is running. You never
            share a password or an access key.
          </p>
        </header>

        {pending.limitReached ? (
          <ErrorState what="a new link" error={pending.error} className="text-left" />
        ) : pending.error || link.isError ? (
          <ErrorState
            what="your connection details"
            error={pending.error ?? link.error}
            onRetry={() => void link.refetch()}
          />
        ) : !l ? (
          <div role="status" aria-label="Preparing your connection" className="flex flex-col gap-4">
            <Skeleton className="h-[330px] w-full rounded-card" />
            <Skeleton className="h-[140px] w-full rounded-card" />
          </div>
        ) : (
          <>
            <ol className="flex flex-col rounded-card border border-subtle bg-surface p-6">
              <Step n={1} title="Open AWS CloudFormation">
                <p className="text-body-s text-secondary">
                  Opens in a new tab with everything filled in. Sign in to the AWS account you want
                  to scan.
                </p>
                {quickCreate ? (
                  <Button asChild variant="primary" size="lg" className="self-start">
                    <a href={quickCreate} target="_blank" rel="noopener noreferrer">
                      <ExternalLink aria-hidden className="size-[18px]!" strokeWidth={1.75} />
                      Open AWS CloudFormation
                      <span className="sr-only">(opens in a new tab)</span>
                    </a>
                  </Button>
                ) : (
                  <p role="alert" className="text-body-s text-red-text">
                    The CloudFormation link looks wrong, so it was blocked. Use the setup guide
                    instead.
                  </p>
                )}
              </Step>
              <Step n={2} title="Tick the acknowledgement and choose Create stack">
                <p className="text-body-s text-secondary">
                  The review page lists every permission, and shows your BurnCheck email so you know
                  the link is yours.
                </p>
              </Step>
              <Step n={3} title="Come back to this tab">
                <p className="text-body-s text-secondary">
                  BurnCheck connects by itself and starts your first scan.
                </p>
              </Step>
            </ol>

            <WaitingCard link={l} email={email} />
            {l.status === "connected" ? (
              <ConnectedPanel link={l} />
            ) : (
              <ManualVerify link={l} prominent={prominentFallback} />
            )}
          </>
        )}
      </div>

      <aside className="flex w-[360px] shrink-0 flex-col gap-4">
        {guide}
        <CanAndCannot />
        <PolicyFacts />
        <PolicyJsonDialog />
      </aside>
    </OnboardingShell>
  );
}
