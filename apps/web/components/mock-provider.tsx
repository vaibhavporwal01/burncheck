"use client";

import dynamic from "next/dynamic";
import { useCallback, useState, type ReactNode } from "react";

/**
 * Starts the MSW service worker before children render, so the first queries are
 * mocked. On by default until the real API exists (prompt 14); set
 * NEXT_PUBLIC_API_MOCKING=disabled to talk to a real API.
 */
export const MOCKING_ENABLED = process.env.NEXT_PUBLIC_API_MOCKING !== "disabled";

// msw/browser has no Node build, so keep it out of the server bundle entirely.
const MswStarter = dynamic(() => import("./msw-starter"), { ssr: false });

export function MockProvider({ children }: { children: ReactNode }) {
  const [ready, setReady] = useState(!MOCKING_ENABLED);
  const onReady = useCallback(() => setReady(true), []);
  return (
    <>
      {MOCKING_ENABLED && !ready ? <MswStarter onReady={onReady} /> : null}
      {ready ? children : null}
    </>
  );
}
