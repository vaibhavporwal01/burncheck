"use client";

import { ArrowUpRight, Eye, Flame, RotateCcw, Send, Sparkles, X } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { Dialog as D, Tooltip } from "radix-ui";
import {
  useEffect,
  useLayoutEffect,
  useRef,
  useState,
  useSyncExternalStore,
  type KeyboardEvent as ReactKeyboardEvent,
} from "react";
import type { Schemas } from "@/lib/api/client";
import { contextFromPath, PAGE_LABEL, SUGGESTIONS } from "@/lib/chat/context";
import { useActiveLink, useReport } from "@/lib/api/hooks";
import { timeAgo } from "@/lib/format";
import { useQuickAskStore } from "@/lib/stores/quick-ask";
import { usePageTitle } from "@/lib/stores/page-title";
import { cn } from "@/lib/utils";

const ASK_PAGE = "/app/ask";

// ---------------------------------------------------------------- platform hint

const subscribeNoop = () => () => {};

function isMac(): boolean {
  const nav = navigator as Navigator & { userAgentData?: { platform?: string } };
  const platform = nav.userAgentData?.platform ?? navigator.platform ?? "";
  return /mac|iphone|ipad/i.test(platform);
}

/** "⌘ J" on macOS, "Ctrl J" elsewhere. Server render uses "Ctrl J" to avoid a mismatch. */
export function useShortcutLabel(): string {
  const mac = useSyncExternalStore(subscribeNoop, isMac, () => false);
  return mac ? "⌘ J" : "Ctrl J";
}

function Kbd({ children }: { children: string }) {
  return (
    <kbd className="rounded-[5px] border border-strong px-1.5 py-px font-mono text-mono-s whitespace-nowrap text-tertiary">
      {children}
    </kbd>
  );
}

// ---------------------------------------------------------------- global shortcut

/** Ctrl/Cmd+J toggles Quick Ask from anywhere (including inside inputs). */
export function useQuickAskShortcut(enabled: boolean) {
  const toggle = useQuickAskStore((s) => s.toggle);
  useEffect(() => {
    if (!enabled) return;
    function onKey(e: KeyboardEvent) {
      if ((e.metaKey || e.ctrlKey) && !e.altKey && !e.shiftKey && e.key.toLowerCase() === "j") {
        e.preventDefault();
        toggle();
      }
    }
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [enabled, toggle]);
}

// ---------------------------------------------------------------- messages

type ChatMessage = Schemas["ChatMessage"];

function Message({ m, onNavigate }: { m: ChatMessage; onNavigate: () => void }) {
  if (m.role === "user") {
    return (
      <div className="flex justify-end">
        <p className="max-w-[85%] rounded-card border border-subtle bg-inset px-[13px] py-[9px] text-body-m whitespace-pre-wrap text-primary">
          {m.content}
        </p>
      </div>
    );
  }
  return (
    <div className="flex flex-col gap-2.5">
      {/* Rendered as plain text, never HTML (SPEC loophole 7). */}
      <p className="text-body-m whitespace-pre-wrap text-primary">{m.content}</p>
      {m.generalKnowledge ? (
        <p className="text-label-s text-tertiary">General AWS knowledge, not from your scan.</p>
      ) : null}
      {m.citations.length > 0 ? (
        <ul className="flex flex-col overflow-hidden rounded-button-l border border-subtle bg-surface">
          {m.citations.map((c) => (
            <li key={`${c.kind}-${c.id}`} className="border-b border-subtle last:border-b-0">
              <Link
                href={c.kind === "finding" ? `/app/findings/${c.id}` : "/app/inventory"}
                onClick={onNavigate}
                className="flex items-center gap-2.5 px-3 py-2.5 hover:bg-inset"
              >
                <span className="flex-1 text-label-m text-primary">{c.label}</span>
                <span className="text-mono-s text-blue-text capitalize">{c.kind}</span>
                <ArrowUpRight aria-hidden size={14} strokeWidth={1.75} className="text-tertiary" />
              </Link>
            </li>
          ))}
        </ul>
      ) : null}
    </div>
  );
}

function Thinking() {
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

// ---------------------------------------------------------------- composer

function Composer({
  onSend,
  disabled,
  autoFocusRef,
}: {
  onSend: (text: string) => void;
  disabled: boolean;
  autoFocusRef: React.RefObject<HTMLTextAreaElement | null>;
}) {
  const [text, setText] = useState("");

  // Grow with content, up to about 6 lines.
  useLayoutEffect(() => {
    const el = autoFocusRef.current;
    if (!el) return;
    el.style.height = "auto";
    el.style.height = `${Math.min(el.scrollHeight, 132)}px`;
  }, [text, autoFocusRef]);

  function submit() {
    if (disabled || !text.trim()) return;
    onSend(text);
    setText("");
  }

  function onKeyDown(e: ReactKeyboardEvent<HTMLTextAreaElement>) {
    if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault();
      submit();
    }
  }

  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        submit();
      }}
      className="flex items-end gap-2.5 rounded-card border border-strong bg-inset py-2 pr-2 pl-3.5 focus-within:border-blue"
    >
      <textarea
        ref={autoFocusRef}
        rows={1}
        value={text}
        maxLength={2000}
        onChange={(e) => setText(e.target.value)}
        onKeyDown={onKeyDown}
        placeholder="Ask about this page"
        aria-label="Message"
        className="min-h-8 flex-1 resize-none bg-transparent py-[5px] text-body-m text-primary outline-none placeholder:text-tertiary"
      />
      <button
        type="submit"
        aria-label="Send"
        disabled={disabled || !text.trim()}
        className="flex size-8 shrink-0 cursor-pointer items-center justify-center rounded-button bg-ember text-on-brand hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-50"
      >
        <Send aria-hidden size={15} strokeWidth={1.75} />
      </button>
    </form>
  );
}

// ---------------------------------------------------------------- panel

/**
 * Quick Ask (DESIGN.md 6): launcher pill bottom-right on every signed-in screen except the
 * full Ask page, Ctrl/Cmd+J, a 420px slide-over with context chip, page-aware suggestions,
 * a "thinking" state (no streaming), focus trap, and Esc to close with focus back on the
 * launcher.
 */
export function QuickAsk() {
  const pathname = usePathname();
  const onAskPage = pathname === ASK_PAGE || pathname.startsWith(`${ASK_PAGE}/`);
  const shortcut = useShortcutLabel();
  // True after hydration, when the shortcut listener is attached (used by e2e tests).
  const ready = useSyncExternalStore(
    subscribeNoop,
    () => true,
    () => false,
  );

  const {
    open,
    setOpen,
    contextRemoved,
    setContextRemoved,
    messages,
    pending,
    error,
    send,
    reset,
  } = useQuickAskStore();

  useQuickAskShortcut(!onAskPage);

  // Never leave the panel open on the full Ask page (e.g. after "Open full chat").
  useEffect(() => {
    if (onAskPage && open) setOpen(false);
  }, [onAskPage, open, setOpen]);

  const launcherRef = useRef<HTMLButtonElement>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const listEndRef = useRef<HTMLDivElement>(null);

  const context = contextFromPath(pathname);
  const { link } = useActiveLink();
  const report = useReport();
  const linkId = link?.id ?? "";
  const alias = link?.accountAlias ?? "your account";
  const scanned = report.data ? `scan ${timeAgo(report.data.scannedAt)}` : "no scan yet";
  const pageTitle = usePageTitle((st) => st.title);
  const pageLabel =
    context.page === "finding" && pageTitle ? `Finding: ${pageTitle}` : PAGE_LABEL[context.page];
  const suggestions = SUGGESTIONS[context.page];

  useEffect(() => {
    listEndRef.current?.scrollIntoView?.({ block: "end" });
  }, [messages.length, pending]);

  // Nothing can be asked until we know which account (link) the question is about.
  const canSend = !!linkId && !pending;

  function ask(text: string) {
    if (!linkId) return;
    void send({ linkId, message: text, context: contextRemoved ? null : context });
  }

  if (onAskPage) return null;

  return (
    <D.Root open={open} onOpenChange={setOpen}>
      <D.Trigger asChild>
        <button
          ref={launcherRef}
          type="button"
          aria-keyshortcuts="Control+J Meta+J"
          data-ready={ready ? "true" : undefined}
          className="fixed right-6 bottom-6 z-40 flex cursor-pointer items-center gap-2.5 rounded-pill border border-strong bg-raised py-2.5 pr-2.5 pl-3 text-label-m text-primary shadow-float hover:bg-inset"
        >
          <Sparkles aria-hidden size={16} strokeWidth={1.75} className="text-ember" />
          Ask BurnCheck
          <Kbd>{shortcut}</Kbd>
        </button>
      </D.Trigger>

      <D.Portal>
        <D.Content
          aria-describedby={undefined}
          onOpenAutoFocus={(e) => {
            e.preventDefault();
            inputRef.current?.focus();
          }}
          onCloseAutoFocus={(e) => {
            e.preventDefault();
            launcherRef.current?.focus();
          }}
          className="fixed top-0 right-0 bottom-0 z-50 flex w-[420px] max-w-full flex-col border-l border-strong bg-raised shadow-panel"
        >
          {/* Header */}
          <div className="flex h-14 shrink-0 items-center gap-2.5 px-4">
            <span className="flex size-6 items-center justify-center rounded-[7px] bg-ember text-on-brand">
              <Flame aria-hidden size={13} strokeWidth={2} />
            </span>
            <D.Title className="text-heading-s text-primary">Ask BurnCheck</D.Title>
            <Kbd>{shortcut}</Kbd>
            <span className="flex-1" />
            {messages.length > 0 ? (
              <IconButton label="New conversation" onClick={reset}>
                <RotateCcw aria-hidden size={16} strokeWidth={1.75} />
              </IconButton>
            ) : null}
            <Tooltip.Root>
              <Tooltip.Trigger asChild>
                <Link
                  href={ASK_PAGE}
                  aria-label="Open full chat"
                  onClick={() => setOpen(false)}
                  className="rounded-badge p-1 text-tertiary hover:bg-inset hover:text-primary"
                >
                  <ArrowUpRight aria-hidden size={16} strokeWidth={1.75} />
                </Link>
              </Tooltip.Trigger>
              <Tooltip.Portal>
                <Tooltip.Content
                  sideOffset={6}
                  className="z-[60] rounded-badge border border-subtle bg-raised px-2 py-1 text-label-s text-secondary shadow-float"
                >
                  Open full chat
                </Tooltip.Content>
              </Tooltip.Portal>
            </Tooltip.Root>
            <D.Close asChild>
              <IconButton label="Close">
                <X aria-hidden size={18} strokeWidth={1.75} />
              </IconButton>
            </D.Close>
          </div>

          {/* Context chip */}
          <div className="flex shrink-0 items-center gap-2 border-y border-subtle bg-inset px-4 py-2.5 text-body-s text-tertiary">
            <Eye aria-hidden size={14} strokeWidth={1.75} className="shrink-0" />
            {contextRemoved ? (
              <>
                <span className="flex-1">No page context. Answers cover your whole account.</span>
                <button
                  type="button"
                  onClick={() => setContextRemoved(false)}
                  className="cursor-pointer text-label-s text-blue-text hover:underline"
                >
                  Add page
                </button>
              </>
            ) : (
              <>
                <span className="min-w-0 flex-1 truncate" data-testid="quick-ask-context">
                  Sees: {pageLabel} · {alias} · {scanned}
                </span>
                <IconButton label="Remove page context" onClick={() => setContextRemoved(true)}>
                  <X aria-hidden size={14} strokeWidth={1.75} />
                </IconButton>
              </>
            )}
          </div>

          {/* Body */}
          <div
            className="flex min-h-0 flex-1 flex-col gap-3.5 overflow-y-auto p-4"
            aria-live="polite"
          >
            {messages.length === 0 && !pending ? (
              <div className="flex flex-col gap-2">
                <p className="text-overline text-tertiary uppercase">Suggested</p>
                {suggestions.map((s) => (
                  <button
                    key={s}
                    type="button"
                    disabled={!canSend}
                    onClick={() => ask(s)}
                    className="cursor-pointer rounded-button border border-subtle px-3 py-2 text-left text-label-m text-secondary hover:border-strong hover:text-primary disabled:cursor-wait disabled:opacity-60"
                  >
                    {s}
                  </button>
                ))}
              </div>
            ) : null}
            {messages.map((m) => (
              <Message key={m.id} m={m} onNavigate={() => setOpen(false)} />
            ))}
            {pending ? <Thinking /> : null}
            {error ? (
              <p role="alert" className="text-body-s text-red-text">
                {error}
              </p>
            ) : null}
            <div ref={listEndRef} />
          </div>

          {/* Composer */}
          <div className="flex shrink-0 flex-col gap-2.5 border-t border-subtle px-4 pt-3 pb-4">
            {messages.length > 0 ? (
              <div className="flex flex-wrap gap-1.5">
                {suggestions.slice(0, 2).map((s) => (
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
            <Composer onSend={ask} disabled={!canSend} autoFocusRef={inputRef} />
            <p className="flex justify-between gap-4 font-mono text-mono-s whitespace-nowrap text-tertiary">
              <span>Enter send · Shift+Enter new line</span>
              <span>Esc close</span>
            </p>
          </div>
        </D.Content>
      </D.Portal>
    </D.Root>
  );
}

function IconButton({
  label,
  className,
  children,
  ...props
}: React.ComponentProps<"button"> & { label: string }) {
  return (
    <button
      type="button"
      aria-label={label}
      className={cn(
        "cursor-pointer rounded-badge p-1 text-tertiary hover:bg-inset hover:text-primary",
        className,
      )}
      {...props}
    >
      {children}
    </button>
  );
}
