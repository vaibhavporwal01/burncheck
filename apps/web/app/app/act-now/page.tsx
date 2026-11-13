import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/shell/page-placeholder";

export const metadata: Metadata = { title: "Act now" };

export default function Page() {
  return <PagePlaceholder title="Act now" prompt={5} />;
}
