import type { Metadata } from "next";
import { Suspense } from "react";
import { FindingDetail } from "@/components/finding/finding-detail";

export const metadata: Metadata = { title: "Finding" };

export default function FindingPage() {
  return (
    <Suspense>
      <FindingDetail />
    </Suspense>
  );
}
