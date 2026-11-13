import type { Metadata } from "next";
import { Gallery } from "./gallery";

export const metadata: Metadata = {
  title: "Components",
  robots: { index: false, follow: false },
};

/** Every base component in both themes, side by side (stacked). Dev reference only. */
export default function ComponentsPage() {
  return (
    <main className="min-w-[1280px]">
      <Gallery theme="dark" />
      <Gallery theme="light" />
    </main>
  );
}
