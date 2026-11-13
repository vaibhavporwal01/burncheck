"use client";

import { Lock, LogIn } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useState } from "react";
import { Logo } from "@/components/bc/logo";
import { Button } from "@/components/ui/button";
import { initAuth, safeNext, SignInError, signInWithGoogle, useAuth } from "@/lib/auth/store";

export function SignInScreen() {
  const router = useRouter();
  const search = useSearchParams();
  const next = safeNext(search.get("next"));
  const status = useAuth((s) => s.status);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    initAuth();
  }, []);

  // Already signed in (or just finished a redirect sign-in): go where they were headed.
  useEffect(() => {
    if (status === "signedIn") router.replace(next);
  }, [status, next, router]);

  async function signIn() {
    setBusy(true);
    setError(null);
    try {
      await signInWithGoogle();
    } catch (err) {
      setError(err instanceof SignInError ? err.message : "Couldn't sign in. Try again.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="flex min-h-screen min-w-[1280px] flex-col items-center justify-center gap-8 bg-canvas px-4">
      <Link href="/" aria-label="BurnCheck home" className="rounded-button">
        <Logo />
      </Link>
      <section
        aria-labelledby="signin-heading"
        className="flex w-[400px] flex-col gap-5 rounded-card border border-subtle bg-surface p-7"
      >
        <div className="flex flex-col gap-1.5">
          <h1 id="signin-heading" className="text-heading-m text-primary">
            Sign in to BurnCheck
          </h1>
          <p className="text-body-s text-secondary">
            Use your Google account. Next, you&apos;ll connect AWS with a read-only role.
          </p>
        </div>
        <Button
          variant="primary"
          size="lg"
          disabled={busy || status === "loading"}
          onClick={() => void signIn()}
        >
          <LogIn aria-hidden strokeWidth={1.75} />
          {busy ? "Opening Google…" : "Continue with Google"}
        </Button>
        {error ? (
          <p role="alert" className="text-body-s text-red-text">
            {error}
          </p>
        ) : null}
        <p className="flex gap-2 border-t border-subtle pt-4 text-body-s text-tertiary">
          <Lock aria-hidden size={14} strokeWidth={1.75} className="mt-[3px] shrink-0" />
          We only use Google to sign you in. BurnCheck never sees your Google password.
        </p>
      </section>
      <p className="text-body-s text-tertiary">
        An independent student project. Not affiliated with Amazon Web Services.
      </p>
    </main>
  );
}
