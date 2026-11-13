"use client";

import { Switch as S } from "radix-ui";
import type { ComponentProps } from "react";
import { cn } from "@/lib/utils";

/** On/off switch. Ember when on: it's an action colour (mint is reserved for fixed/saved). */
export function Switch({ className, ...props }: ComponentProps<typeof S.Root>) {
  return (
    <S.Root
      className={cn(
        "relative inline-flex h-5 w-9 shrink-0 cursor-pointer items-center rounded-pill border border-strong bg-inset transition-colors disabled:cursor-not-allowed disabled:opacity-50 data-[state=checked]:border-ember data-[state=checked]:bg-ember",
        className,
      )}
      {...props}
    >
      <S.Thumb className="block size-3.5 translate-x-0.5 rounded-pill bg-secondary transition-transform data-[state=checked]:translate-x-[18px] data-[state=checked]:bg-on-brand" />
    </S.Root>
  );
}
