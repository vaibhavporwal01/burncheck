"use client";

import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { Mark } from "@/components/bc/logo";
import { initAuth, useAuth } from "@/lib/auth/store";
import { useCurrencyStore } from "@/lib/stores/currency";

/**
 * Client-side route protection for /app, /admin and /connect. This is a UX gate: the
 * Firebase token lives in the browser, so the API is what actually protects data
 * (every request is verified server-side from prompt 11).
 */
export function AuthGate({ children }: { children: ReactNode }) {
  const router = useRouter();
  const pathname = usePathname();
  const search = useSearchParams();
  const { status, user } = useAuth();
  const setCurrencyUser = useCurrencyStore((s) => s.setUser);

  useEffect(() => {
    initAuth();
  }, []);

  useEffect(() => {
    if (status === "signedOut") {
      const qs = search.toString();
      const next = `${pathname}${qs ? `?${qs}` : ""}`;
      router.replace(`/signin?next=${encodeURIComponent(next)}`);
    }
  }, [status, pathname, search, router]);

  // Display currency is saved per user, so a shared lab computer doesn't leak it.
  useEffect(() => {
    if (user) setCurrencyUser(user.uid);
  }, [user, setCurrencyUser]);

  if (status !== "signedIn") {
    return (
      <div
        role="status"
        aria-label="Checking your sign-in"
        className="flex min-h-screen items-center justify-center bg-canvas"
      >
        <Mark size={40} className="animate-pulse" />
      </div>
    );
  }
  return children;
}
