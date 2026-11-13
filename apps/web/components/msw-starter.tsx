"use client";

import { useEffect } from "react";
import { startWorker } from "@/lib/mocks/browser";

/** Browser-only: starts the MSW service worker, then reports ready. */
export default function MswStarter({ onReady }: { onReady: () => void }) {
  useEffect(() => {
    let cancelled = false;
    void startWorker().then(() => {
      if (!cancelled) onReady();
    });
    return () => {
      cancelled = true;
    };
  }, [onReady]);
  return null;
}
