"use client";

import type { ReactNode } from "react";
import { FxRateProvider } from "@/components/bc/money";
import { MockProvider } from "@/components/mock-provider";
import { useFxRate } from "@/lib/api/hooks";

/** Daily USD->INR rate from GET /fx/usd-inr. INR stays unavailable until it loads. */
function FxFromApi({ children }: { children: ReactNode }) {
  const fx = useFxRate();
  return <FxRateProvider rate={fx.data?.rate ?? null}>{children}</FxRateProvider>;
}

/** API-backed providers for signed-in screens only (the landing page stays static). */
export function DataProviders({ children }: { children: ReactNode }) {
  return (
    <MockProvider>
      <FxFromApi>{children}</FxFromApi>
    </MockProvider>
  );
}
