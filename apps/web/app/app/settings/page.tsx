import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/shell/page-placeholder";

export const metadata: Metadata = { title: "Settings" };

export default function Page() {
  return <PagePlaceholder title="Settings" prompt={5} />;
}
