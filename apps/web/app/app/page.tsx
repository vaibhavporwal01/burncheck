import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/shell/page-placeholder";

export const metadata: Metadata = { title: "Home" };

export default function Page() {
  return <PagePlaceholder title="Home" prompt={4} />;
}
