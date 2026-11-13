"use client";

import { Check } from "lucide-react";
import Link from "next/link";
import type { ReactNode } from "react";
import { Logo } from "@/components/bc/logo";
import { useAuth } from "@/lib/auth/store";
import { cn } from "@/lib/utils";

const STEPS = ["Sign in", "Read-only access", "First scan"] as const;

/** Header for the onboarding flow (Figma 14:808): logo, 3-step progress, signed-in email. */
export function OnboardingShell({ step, children }: { step: 2 | 3; children: ReactNode }) {
  const email = useAuth((s) => s.user?.email);
  return (
    <div className="min-h-screen min-w-[1280px] bg-canvas">
      <header className="flex h-16 items-center justify-between border-b border-subtle px-10">
        <Link href="/app" aria-label="BurnCheck home" className="rounded-button">
          <Logo />
        </Link>
        <nav aria-label="Setup progress">
          <ol className="flex items-center gap-4">
            {STEPS.map((label, i) => {
              const n = i + 1;
              const done = n < step;
              const current = n === step;
              return (
                <li key={label} className="flex items-center gap-4">
                  {i > 0 ? <span aria-hidden className="h-px w-9 bg-strong" /> : null}
                  <span
                    aria-current={current ? "step" : undefined}
                    className={cn(
                      "flex items-center gap-2 text-label-m",
                      current || done ? "text-primary" : "text-tertiary",
                    )}
                  >
                    <span
                      className={cn(
                        "flex size-5 items-center justify-center rounded-pill border num text-mono-s",
                        done && "border-mint-border bg-mint-soft text-mint",
                        current && "border-ember bg-ember text-on-brand",
                        !done && !current && "border-strong",
                      )}
                    >
                      {done ? <Check aria-hidden size={12} strokeWidth={2.5} /> : n}
                    </span>
                    {label}
                    {done ? <span className="sr-only">(done)</span> : null}
                  </span>
                </li>
              );
            })}
          </ol>
        </nav>
        <span className="w-[200px] truncate text-right text-body-s text-tertiary">
          {email ?? ""}
        </span>
      </header>
      <main id="main" className="mx-auto flex w-[1080px] max-w-full gap-8 px-4 pt-14 pb-16">
        {children}
      </main>
    </div>
  );
}
