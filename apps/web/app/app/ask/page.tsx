import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/shell/page-placeholder";

export const metadata: Metadata = { title: "Ask" };

export default function Page() {
  return <PagePlaceholder title="Ask" prompt={5} />;
}
