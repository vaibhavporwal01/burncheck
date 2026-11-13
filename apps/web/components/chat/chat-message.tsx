"use client";

import { ArrowUpRight, Bell, Check, Flame, ListChecks, Sparkles } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { toast } from "@/components/ui/toast";
import type { Schemas } from "@/lib/api/client";
import { useSettings, useStartTeardown, useUpdateSettings } from "@/lib/api/hooks";
import { cn } from "@/lib/utils";

type ChatMessage = Schemas["ChatMessage"];
type ChatAction = Schemas["ChatAction"];

function citationHref(c: Schemas["ChatCitation"]): string {
  switch (c.kind) {
    case "finding":
      return `/app/findings/${c.id}`;
    case "resource":
      return "/app/inventory";
    case "project":
      return "/app/inventory?view=projects";
    default:
      return "/app/plan";
  }
}

/**
 * An AI-suggested in-app action. Nothing happens until the user confirms (SPEC "Ask
 * BurnCheck tools": every action needs a confirm tap). The AI never acts on AWS.
 */
function ActionCard({ action, onNavigate }: { action: ChatAction; onNavigate?: () => void }) {
  const router = useRouter();
  const teardown = useStartTeardown();
  const settings = useSettings();
  const updateSettings = useUpdateSettings();
  const [state, setState] = useState<"idle" | "dismissed" | "done">("idle");

  if (state === "dismissed") return null;

  const description =
    action.kind === "start_teardown"
      ? "Resources in a safe delete order. BurnCheck never deletes anything itself."
      : action.kind === "set_runway_alert"
        ? "You'll get a push and an email when the runway drops below this."
        : "Opens the finding so you can add a reason.";

  function confirm() {
    if (action.kind === "start_teardown") {
      teardown.mutate(undefined, {
        onSuccess: (t) => {
          setState("done");
          onNavigate?.();
          router.push(`/app/teardown?id=${t.id}`);
        },
        onError: () => toast.error("Couldn't start the checklist."),
      });
    } else if (action.kind === "set_runway_alert" && action.runwayDays) {
      const current = settings.data?.alerts.runwayDays ?? [];
      const runwayDays = [...new Set([...current, action.runwayDays])]
        .sort((a, b) => b - a)
        .slice(0, 4);
      updateSettings.mutate(
        { alerts: { runwayDays } },
        {
          onSuccess: () => {
            setState("done");
            toast.success(`Runway alert set at ${action.runwayDays} days`);
          },
          onError: () => toast.error("Couldn't save the alert."),
        },
      );
    } else if (action.kind === "snooze_finding" && action.findingId) {
      onNavigate?.();
      router.push(`/app/findings/${action.findingId}`);
    }
  }

  const busy = teardown.isPending || updateSettings.isPending;
  const Icon = action.kind === "set_runway_alert" ? Bell : ListChecks;

  return (
    <div className="flex items-center gap-4 rounded-button-l border border-subtle bg-surface px-4 py-3">
      <div className="flex min-w-0 flex-1 flex-col gap-0.5">
        <p className="text-label-m text-primary">{action.label}</p>
        <p className="text-body-s text-tertiary">{description}</p>
      </div>
      {state === "done" ? (
        <span className="flex items-center gap-1.5 text-label-s text-mint-text">
          <Check aria-hidden size={14} strokeWidth={2} /> Done
        </span>
      ) : (
        <>
          <Button variant="ghost" onClick={() => setState("dismissed")}>
            Not now
          </Button>
          <Button variant="primary" disabled={busy} onClick={confirm}>
            <Icon aria-hidden strokeWidth={1.75} />
            {action.kind === "start_teardown"
              ? "Start checklist"
              : action.kind === "set_runway_alert"
                ? "Set alert"
                : "Open finding"}
          </Button>
        </>
      )}
    </div>
  );
}

export function ChatMessageView({
  m,
  onNavigate,
  compact = false,
}: {
  m: ChatMessage;
  onNavigate?: () => void;
  /** Quick Ask panel: no avatar, tighter. */
  compact?: boolean;
}) {
  if (m.role === "user") {
    return (
      <div className="flex justify-end">
        <p className="max-w-[85%] rounded-card border border-subtle bg-raised px-[13px] py-[9px] text-body-m whitespace-pre-wrap text-primary">
          {m.content}
        </p>
      </div>
    );
  }
  return (
    <div className={cn("flex gap-3", compact && "gap-0")}>
      {!compact ? (
        <span
          aria-hidden
          className="flex size-6 shrink-0 items-center justify-center rounded-[7px] bg-ember text-on-brand"
        >
          <Flame size={13} strokeWidth={2} />
        </span>
      ) : null}
      <div className="flex min-w-0 flex-1 flex-col gap-2.5">
        {/* Plain text only, never HTML or markdown (SPEC loophole 7). */}
        <p className="text-body-m whitespace-pre-wrap text-primary">{m.content}</p>
        {m.generalKnowledge ? (
          <p className="flex items-center gap-1.5 text-label-s text-tertiary">
            <Sparkles aria-hidden size={12} strokeWidth={1.75} />
            General AWS knowledge, not from your scan.
          </p>
        ) : null}
        {m.citations.length > 0 ? (
          <ul className="flex flex-col overflow-hidden rounded-button-l border border-subtle bg-surface">
            {m.citations.map((c) => {
              const [head, rest] = c.label.split(" · ");
              return (
                <li key={`${c.kind}-${c.id}`} className="border-subtle not-last:border-b">
                  <Link
                    href={citationHref(c)}
                    onClick={onNavigate}
                    className="flex items-center gap-2.5 px-3 py-2.5 hover:bg-inset"
                  >
                    <span
                      className={cn(
                        "truncate",
                        rest ? "num text-mono-s text-blue-text" : "text-label-m text-primary",
                      )}
                    >
                      {head}
                    </span>
                    {rest ? (
                      <span className="truncate text-body-s text-secondary">{rest}</span>
                    ) : null}
                    <span className="flex-1" />
                    <span className="text-mono-s text-tertiary capitalize">{c.kind}</span>
                    <ArrowUpRight
                      aria-hidden
                      size={14}
                      strokeWidth={1.75}
                      className="text-tertiary"
                    />
                  </Link>
                </li>
              );
            })}
          </ul>
        ) : null}
        {m.actions.map((a, i) => (
          <ActionCard key={i} action={a} onNavigate={onNavigate} />
        ))}
      </div>
    </div>
  );
}

export function Thinking() {
  return (
    <div role="status" className="flex items-center gap-2 text-body-s text-tertiary">
      <Sparkles aria-hidden size={14} strokeWidth={1.75} className="text-ember" />
      Thinking
      <span aria-hidden className="flex gap-0.5">
        {[0, 1, 2].map((i) => (
          <span
            key={i}
            className="size-1 rounded-full bg-tertiary"
            style={{ animation: `bc-blink 1.2s ${i * 0.2}s infinite` }}
          />
        ))}
      </span>
    </div>
  );
}
