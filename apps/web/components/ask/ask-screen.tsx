"use client";

import { Check, MessageSquare, RotateCcw } from "lucide-react";
import { useEffect, useRef } from "react";
import { ChatMessageView, Thinking } from "@/components/chat/chat-message";
import { Composer } from "@/components/chat/composer";
import { EmptyState } from "@/components/bc/empty-state";
import { PageHeader } from "@/components/bc/page-header";
import { Button } from "@/components/ui/button";
import type { Schemas } from "@/lib/api/client";
import { useLinkId } from "@/lib/api/hooks";
import { SUGGESTIONS } from "@/lib/chat/context";
import { useQuickAskStore } from "@/lib/stores/quick-ask";
import { cn } from "@/lib/utils";

const PROVIDER_LABEL: Record<Schemas["ChatTrace"]["provider"], string> = {
  groq: "Groq",
  bedrock: "Amazon Bedrock",
};

const NUMBER_CHECK: Record<Schemas["ChatTrace"]["numberCheck"], { label: string; tone: string }> = {
  passed: { label: "Passed", tone: "text-mint-text" },
  failed: { label: "Failed", tone: "text-red-text" },
  skipped: { label: "No numbers", tone: "text-tertiary" },
};

const ASK_SUGGESTIONS = [
  "Why did my credits drop so fast this week?",
  "What is still running from the workshop?",
  "Is it safe to delete the NAT gateway?",
  "Alert me when runway is under 10 days",
];

/** Transparency for the latest answer: tools called, provider, number check. */
function TracePanel({ trace }: { trace: Schemas["ChatTrace"] | undefined }) {
  return (
    <>
      <section
        aria-labelledby="tools-heading"
        className="flex flex-col gap-3 rounded-card border border-subtle bg-surface p-[18px]"
      >
        <div className="flex items-start justify-between">
          <h2 id="tools-heading" className="text-label-m text-primary">
            Tool calls for this answer
          </h2>
          <span className="num text-mono-s text-tertiary">{trace?.toolCalls.length ?? 0}</span>
        </div>
        {trace && trace.toolCalls.length > 0 ? (
          <ul className="flex flex-col gap-2">
            {trace.toolCalls.map((t, i) => (
              <li key={`${t.name}-${i}`} className="flex items-center gap-2">
                <Check aria-hidden size={13} strokeWidth={2} className="text-mint" />
                <span className="flex-1 truncate num text-mono-s text-primary">{t.name}</span>
                <span className="num text-mono-s text-tertiary">{t.durationMs} ms</span>
              </li>
            ))}
          </ul>
        ) : (
          <p className="text-body-s text-tertiary">
            Ask a question to see which read-only tools ran.
          </p>
        )}
      </section>
      {trace ? (
        <section
          aria-label="Answer details"
          className="rounded-card border border-subtle bg-surface px-[18px] py-2.5"
        >
          <dl>
            {[
              ["Provider", PROVIDER_LABEL[trace.provider], false],
              ["Model", trace.model, true],
              ["Fallback", trace.fallbackUsed ? "Used" : "Bedrock Nova Lite (not needed)", false],
            ].map(([k, v, mono]) => (
              <div
                key={String(k)}
                className="flex justify-between gap-4 border-b border-subtle py-2"
              >
                <dt className="text-body-s text-tertiary">{k}</dt>
                <dd
                  className={cn(
                    "text-right text-primary",
                    mono ? "num text-mono-s" : "text-body-s",
                  )}
                >
                  {v}
                </dd>
              </div>
            ))}
            <div className="flex justify-between gap-4 py-2">
              <dt className="text-body-s text-tertiary">Number check</dt>
              <dd className={cn("text-body-s", NUMBER_CHECK[trace.numberCheck].tone)}>
                {NUMBER_CHECK[trace.numberCheck].label}
              </dd>
            </div>
          </dl>
        </section>
      ) : null}
      <section
        aria-labelledby="can-do-heading"
        className="flex flex-col gap-2 rounded-card border border-subtle bg-surface p-[18px]"
      >
        <h2 id="can-do-heading" className="text-overline text-tertiary uppercase">
          What it can do
        </h2>
        <p className="text-body-s text-secondary">
          Read your findings, inventory, history and prices. Suggest in-app actions that you
          confirm. It has no access to AWS.
        </p>
      </section>
    </>
  );
}

/**
 * Full Ask page. Shares the conversation with Quick Ask (same store), so "Open full chat"
 * continues where the panel left off. No streaming: "thinking", then the full answer.
 */
export function AskScreen() {
  const linkId = useLinkId();
  const { messages, pending, error, quota, send, reset } = useQuickAskStore();
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const endRef = useRef<HTMLDivElement>(null);
  const lastTrace = [...messages].reverse().find((m) => m.role === "assistant")?.trace;
  const canSend = !!linkId && !pending && quota?.remaining !== 0;

  useEffect(() => {
    inputRef.current?.focus();
  }, []);
  useEffect(() => {
    endRef.current?.scrollIntoView?.({ block: "end" });
  }, [messages.length, pending]);

  function ask(text: string) {
    if (!linkId) return;
    void send({ linkId, message: text, context: { page: "ask" } });
  }

  return (
    <div className="flex items-start gap-8">
      <div className="flex min-w-0 flex-1 flex-col gap-5">
        <PageHeader
          title="Ask BurnCheck"
          description="Answers come from your latest scan. Every number is from a tool call, not the model."
          actions={
            messages.length > 0 ? (
              <Button variant="ghost" onClick={reset}>
                <RotateCcw aria-hidden strokeWidth={1.75} />
                New conversation
              </Button>
            ) : null
          }
        />

        <div aria-live="polite" className="flex flex-col gap-5">
          {messages.length === 0 && !pending ? (
            <EmptyState
              icon={MessageSquare}
              title="Ask anything about your account"
              description="In English or Hinglish. Answers cite your findings, and any action needs your confirmation."
              action={
                <div className="flex flex-wrap justify-center gap-1.5">
                  {ASK_SUGGESTIONS.slice(0, 3).map((s) => (
                    <button
                      key={s}
                      type="button"
                      disabled={!canSend}
                      onClick={() => ask(s)}
                      className="cursor-pointer rounded-button border border-subtle px-2.5 py-1.5 text-label-s text-secondary hover:border-strong hover:text-primary disabled:opacity-50"
                    >
                      {s}
                    </button>
                  ))}
                </div>
              }
            />
          ) : null}
          {messages.map((m) => (
            <ChatMessageView key={m.id} m={m} />
          ))}
          {pending ? <Thinking /> : null}
          {error ? (
            <p role="alert" className="text-body-s text-red-text">
              {error}
            </p>
          ) : null}
          <div ref={endRef} />
        </div>

        <div className="flex flex-col gap-2.5">
          <Composer
            onSend={ask}
            disabled={!canSend}
            autoFocusRef={inputRef}
            placeholder="Ask about your account"
            className="border-subtle bg-surface"
            trailing={
              quota ? (
                <span className="self-center num text-mono-s whitespace-nowrap text-tertiary">
                  {quota.remaining} of {quota.limit} left today
                </span>
              ) : null
            }
          />
          {messages.length > 0 ? (
            <div className="flex flex-wrap gap-1.5">
              {[...ASK_SUGGESTIONS.slice(1), SUGGESTIONS.home[2]!].slice(0, 3).map((s) => (
                <button
                  key={s}
                  type="button"
                  disabled={!canSend}
                  onClick={() => ask(s)}
                  className="cursor-pointer rounded-button border border-subtle px-2.5 py-1.5 text-label-s text-secondary hover:border-strong hover:text-primary disabled:opacity-50"
                >
                  {s}
                </button>
              ))}
            </div>
          ) : null}
        </div>
      </div>

      <aside className="sticky top-7 flex w-[320px] shrink-0 flex-col gap-4">
        <TracePanel trace={lastTrace} />
      </aside>
    </div>
  );
}
