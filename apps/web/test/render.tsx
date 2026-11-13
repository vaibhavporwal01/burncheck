import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, type RenderOptions } from "@testing-library/react";
import { Tooltip } from "radix-ui";
import type { ReactElement, ReactNode } from "react";
import { FxRateProvider } from "@/components/bc/money";

/** Render with a fresh QueryClient (no retries) and the app's lightweight providers. */
export function renderWithProviders(
  ui: ReactElement,
  { rate = null, ...options }: RenderOptions & { rate?: number | null } = {},
) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false, staleTime: Infinity }, mutations: { retry: false } },
  });
  function Wrapper({ children }: { children: ReactNode }) {
    return (
      <QueryClientProvider client={client}>
        <Tooltip.Provider>
          <FxRateProvider rate={rate}>{children}</FxRateProvider>
        </Tooltip.Provider>
      </QueryClientProvider>
    );
  }
  return { client, ...render(ui, { wrapper: Wrapper, ...options }) };
}
