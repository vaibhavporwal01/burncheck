"use client";

import { toast } from "@/components/ui/toast";

/** Copy text and confirm with a toast; falls back to a manual-copy hint. */
export async function copyText(text: string, what: string): Promise<boolean> {
  try {
    await navigator.clipboard.writeText(text);
    toast.success(`${what} copied`);
    return true;
  } catch {
    toast.error("Couldn't copy. Select the text and copy it manually.");
    return false;
  }
}
