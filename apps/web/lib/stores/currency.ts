"use client";

import { create } from "zustand";
import { createJSONStorage, persist } from "zustand/middleware";
import type { Currency } from "@/lib/money";

/** Signed-out or not-yet-known user. Replaced by the Firebase uid in prompt 6. */
export const ANONYMOUS_USER = "anon";

interface CurrencyState {
  userId: string;
  /** Saved choice per user, so a shared browser doesn't leak one user's choice to another. */
  byUser: Record<string, Currency>;
  setUser: (userId: string) => void;
  setCurrency: (currency: Currency) => void;
}

export const useCurrencyStore = create<CurrencyState>()(
  persist(
    (set) => ({
      userId: ANONYMOUS_USER,
      byUser: {},
      setUser: (userId) => set({ userId }),
      setCurrency: (currency) => set((s) => ({ byUser: { ...s.byUser, [s.userId]: currency } })),
    }),
    {
      name: "bc-currency",
      version: 1,
      // Browser only. Rehydrated after mount (see Providers) so server and first client
      // render agree on USD and there is no hydration mismatch.
      storage: createJSONStorage(() => window.localStorage),
      skipHydration: true,
      partialize: (s) => ({ byUser: s.byUser }),
    },
  ),
);

/** The current user's display currency. USD is the default everywhere. */
export function useCurrency(): Currency {
  return useCurrencyStore((s) => s.byUser[s.userId] ?? "USD");
}
