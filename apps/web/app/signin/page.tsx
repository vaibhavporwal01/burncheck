import type { Metadata } from "next";
import { Suspense } from "react";
import { SignInScreen } from "@/components/auth/signin-screen";

export const metadata: Metadata = { title: "Sign in", robots: { index: false, follow: false } };

export default function SignInPage() {
  return (
    <Suspense>
      <SignInScreen />
    </Suspense>
  );
}
