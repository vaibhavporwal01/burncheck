"use client";

import { create } from "zustand";
import { ApiError, type Schemas } from "@/lib/api/client";
import { sendChat } from "@/lib/api/hooks";

type ChatMessage = Schemas["ChatMessage"];
type ChatContext = Schemas["ChatContext"];

/**
 * Quick Ask panel state plus the conversation. The full Ask page (/app/ask, prompt 5)
 * reads the same conversation, so "Open full chat" continues where the panel left off.
 */
interface QuickAskState {
  open: boolean;
  setOpen: (open: boolean) => void;
  toggle: () => void;

  /** The user removed the context chip: send `context: null`. */
  contextRemoved: boolean;
  setContextRemoved: (removed: boolean) => void;

  conversationId: string | null;
  messages: ChatMessage[];
  /** A message is in flight: show the "thinking" state. */
  pending: boolean;
  error: string | null;
  /** Chat messages left today, from the last response. */
  quota: { remaining: number; limit: number } | null;
  send: (input: { linkId: string; message: string; context: ChatContext | null }) => Promise<void>;
  reset: () => void;
}

/** POST /v1/ai/chat (MSW in dev and tests). Swappable in tests. */
export const chatTransport = { send: sendChat };

export const useQuickAskStore = create<QuickAskState>()((set, get) => ({
  open: false,
  setOpen: (open) => set({ open }),
  toggle: () => set((s) => ({ open: !s.open })),

  contextRemoved: false,
  setContextRemoved: (contextRemoved) => set({ contextRemoved }),

  conversationId: null,
  messages: [],
  pending: false,
  error: null,
  quota: null,

  send: async ({ linkId, message, context }) => {
    const text = message.trim();
    if (!text || get().pending) return;

    // Show the user's message immediately; the server echo replaces it.
    const optimistic: ChatMessage = {
      id: `local-${Date.now()}`,
      role: "user",
      content: text,
      createdAt: new Date().toISOString(),
      citations: [],
      actions: [],
      generalKnowledge: false,
    };
    set((s) => ({ messages: [...s.messages, optimistic], pending: true, error: null }));

    try {
      const res = await chatTransport.send({
        linkId,
        message: text,
        context,
        ...(get().conversationId ? { conversationId: get().conversationId! } : {}),
      });
      set((s) => ({
        conversationId: res.conversationId,
        messages: [...s.messages.filter((m) => m.id !== optimistic.id), res.userMessage, res.reply],
        pending: false,
        quota: res.quota ?? s.quota,
      }));
    } catch (err) {
      const quota = err instanceof ApiError && err.status === 429;
      set({
        pending: false,
        error: quota
          ? "Daily limit reached, resets at midnight."
          : "Couldn't get an answer. Try again.",
      });
    }
  },

  reset: () => set({ conversationId: null, messages: [], pending: false, error: null }),
}));
