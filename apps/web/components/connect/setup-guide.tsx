"use client";

import { Check, Copy, ExternalLink, X } from "lucide-react";
import { Dialog as D, Tabs } from "radix-ui";
import { useState } from "react";
import { ConsolePath } from "@/components/bc/console-path";
import { Button } from "@/components/ui/button";
import type { Schemas } from "@/lib/api/client";
import { copyText } from "@/lib/clipboard";
import { maskExternalId } from "@/lib/format";
import policy from "@/lib/generated/readonly-policy.json";
import { fill, setupGuide, type GuideTab, type GuideVars } from "@/lib/setup-guide";
import { buildTrustPolicy } from "@/lib/trust-policy";
import { safeConsoleUrl } from "@/lib/validation";

type TabId = GuideTab["id"];

const json = (v: unknown) => JSON.stringify(v, null, 2);

/** Exactly the template's permissions policy (generated at build time, CLAUDE.md rule 1). */
export const permissionsPolicyJson = json(policy.policyDocument);

function Overline({ children }: { children: React.ReactNode }) {
  return <h3 className="text-overline text-tertiary uppercase">{children}</h3>;
}

function BeforeYouStart() {
  return (
    <section className="rounded-card border border-subtle bg-inset p-4">
      <Overline>Before you start</Overline>
      <ul className="mt-3 flex flex-col gap-2.5">
        {setupGuide.beforeYouStart.map((b) => (
          <li key={b.text} className="flex gap-3 text-body-s text-secondary">
            {b.ok ? (
              <Check
                aria-label="Yes"
                size={14}
                strokeWidth={2}
                className="mt-0.5 shrink-0 text-mint"
              />
            ) : (
              <X aria-label="No" size={14} strokeWidth={2} className="mt-0.5 shrink-0 text-red" />
            )}
            <span className={b.ok ? undefined : "text-primary"}>{b.text}</span>
          </li>
        ))}
      </ul>
    </section>
  );
}

function TabBody({
  tab,
  vars,
  trustPolicyJson,
}: {
  tab: GuideTab;
  vars: GuideVars;
  trustPolicyJson: string | null;
}) {
  return (
    <div className="flex flex-col gap-6">
      <BeforeYouStart />
      <ol className="flex flex-col gap-5">
        {tab.steps.map((s, i) => (
          <li key={s.title} className="flex gap-3">
            <span
              aria-hidden
              className="flex size-6 shrink-0 items-center justify-center rounded-badge border border-subtle bg-inset num text-mono-s text-primary"
            >
              {i + 1}
            </span>
            <div className="flex min-w-0 flex-col gap-1.5">
              <h4 className="text-label-m text-primary">
                <span className="sr-only">Step {i + 1}: </span>
                {s.title}
              </h4>
              <p className="text-body-s text-secondary">{fill(s.body, vars)}</p>
              {s.path ? <ConsolePath path={fill(s.path, vars)} /> : null}
              {s.copy === "trustPolicy" ? (
                trustPolicyJson ? (
                  <Button
                    variant="secondary"
                    size="md"
                    className="self-start"
                    onClick={() => void copyText(trustPolicyJson, "Trust policy JSON")}
                  >
                    <Copy aria-hidden strokeWidth={1.75} />
                    Copy trust policy JSON
                  </Button>
                ) : (
                  <p role="alert" className="text-body-s text-red-text">
                    The trust policy couldn&apos;t be prepared. Use the CloudFormation tab instead.
                  </p>
                )
              ) : null}
              {s.copy === "permissionsPolicy" ? (
                <Button
                  variant="secondary"
                  size="md"
                  className="self-start"
                  onClick={() => void copyText(permissionsPolicyJson, "Policy JSON")}
                >
                  <Copy aria-hidden strokeWidth={1.75} />
                  Copy policy JSON
                </Button>
              ) : null}
            </div>
          </li>
        ))}
      </ol>

      <section className="flex flex-col gap-3 border-t border-subtle pt-5">
        <Overline>If something goes wrong</Overline>
        <dl className="flex flex-col gap-3">
          {tab.troubleshooting.map((t) => (
            <div key={t.error} className="flex flex-col gap-1">
              <dt className="num text-mono-s text-amber-text">{t.error}</dt>
              <dd className="text-body-s text-secondary">{fill(t.fix, vars)}</dd>
            </div>
          ))}
        </dl>
      </section>

      <section className="flex flex-col gap-3 border-t border-subtle pt-5">
        <Overline>Remove access anytime</Overline>
        <p className="text-body-s text-secondary">{fill(tab.removeAccess.body, vars)}</p>
        <ConsolePath path={fill(tab.removeAccess.path, vars)} />
      </section>
    </div>
  );
}

/** "New to AWS?" card plus the 560px setup guide drawer (DESIGN §7, Figma 29:1777 / 29:2012). */
export function SetupGuide({ link }: { link: Schemas["Link"] | undefined }) {
  const [tab, setTab] = useState<TabId>("cloudformation");
  const vars: GuideVars = {
    externalId: link ? maskExternalId(link.externalId) : "(shown on the main page)",
    roleName: link?.roleName ?? "BurnCheckReadOnly-…",
  };
  let trustPolicyJson: string | null = null;
  try {
    trustPolicyJson = link ? json(buildTrustPolicy(link.scannerRoleArn, link.externalId)) : null;
  } catch {
    trustPolicyJson = null;
  }
  const quickCreate = link ? safeConsoleUrl(link.quickCreateUrl) : null;

  return (
    <D.Root>
      <section className="flex flex-col gap-3 rounded-card border border-subtle bg-surface p-5">
        <div className="flex flex-col gap-1">
          <h2 className="text-label-m text-primary">New to AWS?</h2>
          <p className="text-body-s text-secondary">
            A step-by-step guide with console paths, what to check, and what to do if a step fails.
          </p>
        </div>
        <D.Trigger asChild>
          <Button variant="secondary" className="self-start">
            Open the setup guide
          </Button>
        </D.Trigger>
      </section>

      <D.Portal>
        <D.Overlay className="fixed inset-0 z-50 bg-scrim" />
        <D.Content
          aria-describedby="setup-guide-subtitle"
          className="fixed inset-y-0 right-0 z-50 flex w-[min(560px,100vw)] flex-col border-l border-subtle bg-raised shadow-float focus:outline-none"
        >
          <Tabs.Root
            value={tab}
            onValueChange={(v) => setTab(v as TabId)}
            className="flex min-h-0 flex-1 flex-col"
          >
            <header className="flex flex-col gap-4 px-8 pt-8 pb-4">
              <div className="flex items-start justify-between gap-4">
                <div className="flex flex-col gap-1">
                  <D.Title className="text-heading-m text-primary">{setupGuide.title}</D.Title>
                  <D.Description id="setup-guide-subtitle" className="text-body-s text-secondary">
                    {setupGuide.subtitle}
                  </D.Description>
                </div>
                <D.Close asChild>
                  <button
                    type="button"
                    aria-label="Close setup guide"
                    className="cursor-pointer rounded-[5px] border border-strong px-1.5 py-px font-mono text-mono-s text-tertiary hover:text-primary"
                  >
                    Esc
                  </button>
                </D.Close>
              </div>
              <Tabs.List
                aria-label="Setup method"
                className="grid grid-cols-2 gap-1 rounded-card border border-subtle bg-inset p-1"
              >
                {setupGuide.tabs.map((t) => (
                  <Tabs.Trigger
                    key={t.id}
                    value={t.id}
                    className="cursor-pointer rounded-button px-3 py-2 text-label-m text-tertiary hover:text-primary data-[state=active]:border data-[state=active]:border-strong data-[state=active]:bg-surface data-[state=active]:text-primary"
                  >
                    {t.label}
                    {t.badge ? ` · ${t.badge}` : null}
                  </Tabs.Trigger>
                ))}
              </Tabs.List>
            </header>

            <div className="min-h-0 flex-1 overflow-y-auto px-8 pb-6">
              {setupGuide.tabs.map((t) => (
                <Tabs.Content key={t.id} value={t.id} className="focus:outline-none">
                  <TabBody tab={t} vars={vars} trustPolicyJson={trustPolicyJson} />
                </Tabs.Content>
              ))}
            </div>

            <footer className="flex items-center gap-4 border-t border-subtle px-8 py-5">
              {tab === "cloudformation" ? (
                quickCreate ? (
                  <Button asChild variant="primary" size="lg">
                    <a href={quickCreate} target="_blank" rel="noopener noreferrer">
                      <ExternalLink aria-hidden className="size-[18px]!" strokeWidth={1.75} />
                      Open AWS CloudFormation
                      <span className="sr-only">(opens in a new tab)</span>
                    </a>
                  </Button>
                ) : null
              ) : (
                <Button
                  variant="primary"
                  size="lg"
                  onClick={() => void copyText(permissionsPolicyJson, "Policy JSON")}
                >
                  <Copy aria-hidden className="size-[18px]!" strokeWidth={1.75} />
                  Copy policy JSON
                </Button>
              )}
              <D.Close asChild>
                <Button variant="ghost">Back to setup</Button>
              </D.Close>
            </footer>
          </Tabs.Root>
        </D.Content>
      </D.Portal>
    </D.Root>
  );
}
