"use client";

import { useTheme } from "next-themes";
import { Toaster as Sonner, toast } from "sonner";

/** App-wide toaster (sonner), styled with our tokens. Call `toast(...)` anywhere. */
export function Toaster() {
  const { resolvedTheme } = useTheme();
  return (
    <Sonner
      theme={resolvedTheme === "light" ? "light" : "dark"}
      position="bottom-left"
      toastOptions={{
        classNames: {
          toast:
            "rounded-card! border! border-subtle! bg-raised! text-primary! shadow-float! font-sans! text-body-s!",
          description: "text-secondary!",
          success: "[&_[data-icon]]:text-mint!",
          error: "[&_[data-icon]]:text-red!",
          actionButton: "bg-ember! text-on-brand!",
        },
      }}
    />
  );
}

export { toast };
