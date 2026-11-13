"use client";

import { ThemeProvider } from "next-themes";
import { Tooltip } from "radix-ui";
import { useEffect, type ReactNode } from "react";
import { FxRateProvider } from "@/components/bc/money";
import { Toaster } from "@/components/ui/toast";
import { useCurrencyStore } from "@/lib/stores/currency";

/** Client-side providers for the whole app. */
export function Providers({ children }: { children: ReactNode }) {
  useEffect(() => {
    void useCurrencyStore.persist.rehydrate();
  }, []);

  return (
    <ThemeProvider attribute="class" defaultTheme="dark" enableSystem disableTransitionOnChange>
      <Tooltip.Provider delayDuration={300}>
        {/* The real rate comes from GET /fx/usd-inr (prompt 4). Until then INR is unavailable. */}
        <FxRateProvider rate={null}>{children}</FxRateProvider>
        <Toaster />
      </Tooltip.Provider>
    </ThemeProvider>
  );
}
