import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/shell/page-placeholder";

export const metadata: Metadata = { title: "Plan" };

export default function Page() {
  return <PagePlaceholder title="Plan" prompt={5} />;
}
