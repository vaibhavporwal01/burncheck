"use client";

import { create } from "zustand";
import type { Schemas } from "@/lib/api/client";
import { mockChat } from "@/lib/chat/mock";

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
  send: (input: { linkId: string; message: string; context: ChatContext | null }) => Promise<void>;
  reset: () => void;
}

/** Swappable for tests and for the real API client (prompt 4 / 14). */
export const chatTransport = { send: mockChat };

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
      }));
    } catch {
      set({ pending: false, error: "Couldn't get an answer. Try again." });
    }
  },

  reset: () => set({ conversationId: null, messages: [], pending: false, error: null }),
}));
