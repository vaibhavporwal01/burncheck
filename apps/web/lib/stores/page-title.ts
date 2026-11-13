"use client";

import { useEffect } from "react";
import { create } from "zustand";

/** Detail pages publish their title for the breadcrumb (e.g. a finding's title). */
export const usePageTitle = create<{ title: string | null; set: (t: string | null) => void }>()(
  (set) => ({ title: null, set: (title) => set({ title }) }),
);

export function useSetPageTitle(title: string | null | undefined) {
  const set = usePageTitle((s) => s.set);
  useEffect(() => {
    set(title ?? null);
    return () => set(null);
  }, [title, set]);
}
