import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/shell/page-placeholder";

export const metadata: Metadata = { title: "History" };

export default function Page() {
  return <PagePlaceholder title="History" prompt={5} />;
}
