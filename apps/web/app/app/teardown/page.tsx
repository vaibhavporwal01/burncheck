import type { Metadata } from "next";
import { Suspense } from "react";
import { TeardownScreen } from "@/components/teardown/teardown-screen";

export const metadata: Metadata = { title: "Teardown check" };

export default function TeardownPage() {
  return (
    <Suspense>
      <TeardownScreen />
    </Suspense>
  );
}
