"use client";

import { useSyncExternalStore } from "react";

const MINUTE = 60_000;

function subscribe(cb: () => void) {
  const t = setInterval(cb, MINUTE);
  return () => clearInterval(t);
}
// Rounded to the minute so the snapshot is stable between ticks.
const snapshot = () => Math.floor(Date.now() / MINUTE) * MINUTE;

/** Current time, updated once a minute. Keeps render pure (no Date.now() in render). */
export function useNow(): number {
  return useSyncExternalStore(subscribe, snapshot, snapshot);
}
