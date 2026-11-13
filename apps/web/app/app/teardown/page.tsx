import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/shell/page-placeholder";

export const metadata: Metadata = { title: "Teardown" };

export default function Page() {
  return <PagePlaceholder title="Teardown" prompt={5} />;
}
