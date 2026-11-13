"use client";

import { Send } from "lucide-react";
import { useLayoutEffect, useState, type KeyboardEvent as ReactKeyboardEvent } from "react";
import { cn } from "@/lib/utils";

/** Chat input: Enter sends, Shift+Enter adds a line, grows to about 6 lines. */

export function Composer({
  onSend,
  disabled,
  autoFocusRef,
  placeholder = "Ask about this page",
  trailing,
  className,
}: {
  onSend: (text: string) => void;
  disabled: boolean;
  autoFocusRef: React.RefObject<HTMLTextAreaElement | null>;
  placeholder?: string;
  /** Shown before the send button (e.g. "17 of 20 left today"). */
  trailing?: React.ReactNode;
  className?: string;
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
      className={cn(
        "flex items-end gap-2.5 rounded-card border border-strong bg-inset py-2 pr-2 pl-3.5 focus-within:border-blue",
        className,
      )}
    >
      <textarea
        ref={autoFocusRef}
        rows={1}
        value={text}
        maxLength={2000}
        onChange={(e) => setText(e.target.value)}
        onKeyDown={onKeyDown}
        placeholder={placeholder}
        aria-label="Message"
        className="min-h-8 flex-1 resize-none bg-transparent py-[5px] text-body-m text-primary outline-none placeholder:text-tertiary"
      />
      {trailing}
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
