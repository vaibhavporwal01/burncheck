import type { Metadata } from "next";
import { ActNowScreen } from "@/components/act-now/act-now-screen";

export const metadata: Metadata = { title: "Act now" };

export default function ActNowPage() {
  return <ActNowScreen />;
}
