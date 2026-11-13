import { Suspense, type ReactNode } from "react";
import { AuthGate } from "@/components/auth/auth-gate";
import { QuickAsk } from "@/components/quick-ask/quick-ask";
import { DataProviders } from "./data-providers";
import { RequireLink } from "./require-link";
import { Sidebar } from "./sidebar";
import { TopBar } from "./top-bar";

/** Signed-in shell (DESIGN.md 4): 248px sidebar, 56px top bar, content 28/32 padding. */
export function AppShell({ children }: { children: ReactNode }) {
  return (
    <Suspense>
      <AuthGate>
        <DataProviders>
          <RequireLink />
          <div className="flex min-h-screen min-w-[1280px] bg-canvas">
            <a
              href="#main"
              className="sr-only z-50 rounded-button bg-raised px-3 py-2 text-label-m focus:not-sr-only focus:fixed focus:top-2 focus:left-2"
            >
              Skip to content
            </a>
            <Sidebar />
            <div className="flex min-w-0 flex-1 flex-col">
              <TopBar />
              <main
                id="main"
                tabIndex={-1}
                className="flex flex-1 flex-col gap-5 px-8 pt-7 pb-10 outline-none"
              >
                {children}
              </main>
            </div>
            <QuickAsk />
          </div>
        </DataProviders>
      </AuthGate>
    </Suspense>
  );
}
