"use client";

import { create } from "zustand";

/** Top-bar region scope. `null` means all regions. */
interface RegionState {
  region: string | null;
  setRegion: (region: string | null) => void;
}

export const useRegionStore = create<RegionState>()((set) => ({
  region: null,
  setRegion: (region) => set({ region }),
}));
