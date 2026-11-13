import type { Metadata } from "next";
import { Suspense } from "react";
import { InventoryScreen } from "@/components/inventory/inventory-screen";

export const metadata: Metadata = { title: "Inventory" };

export default function InventoryPage() {
  // useSearchParams (?q=) needs a Suspense boundary under cacheComponents.
  return (
    <Suspense>
      <InventoryScreen />
    </Suspense>
  );
}
