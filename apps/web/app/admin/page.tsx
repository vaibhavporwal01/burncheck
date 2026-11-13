import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/shell/page-placeholder";

export const metadata: Metadata = { title: "Admin" };

export default function Page() {
  return <PagePlaceholder title="Admin" prompt={5} />;
}
