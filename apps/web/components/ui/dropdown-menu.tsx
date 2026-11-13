"use client";

import { Check } from "lucide-react";
import { DropdownMenu as DM } from "radix-ui";
import type { ComponentProps } from "react";
import { cn } from "@/lib/utils";

export const DropdownMenu = DM.Root;
export const DropdownMenuTrigger = DM.Trigger;
export const DropdownMenuGroup = DM.Group;
export const DropdownMenuRadioGroup = DM.RadioGroup;

export function DropdownMenuContent({
  className,
  sideOffset = 6,
  ...props
}: ComponentProps<typeof DM.Content>) {
  return (
    <DM.Portal>
      <DM.Content
        sideOffset={sideOffset}
        className={cn(
          "z-50 min-w-48 rounded-button border border-subtle bg-raised p-1 text-label-m text-primary shadow-float",
          className,
        )}
        {...props}
      />
    </DM.Portal>
  );
}

const itemClass =
  "flex cursor-pointer items-center gap-2 rounded-badge px-2 py-1.5 outline-none select-none data-[disabled]:pointer-events-none data-[disabled]:opacity-50 data-[highlighted]:bg-inset [&_svg]:size-4 [&_svg]:shrink-0 [&_svg]:text-tertiary";

export function DropdownMenuItem({ className, ...props }: ComponentProps<typeof DM.Item>) {
  return <DM.Item className={cn(itemClass, className)} {...props} />;
}

export function DropdownMenuRadioItem({
  className,
  children,
  ...props
}: ComponentProps<typeof DM.RadioItem>) {
  return (
    <DM.RadioItem className={cn(itemClass, "pr-7", className)} {...props}>
      {children}
      <DM.ItemIndicator className="ml-auto">
        <Check aria-hidden strokeWidth={1.75} />
      </DM.ItemIndicator>
    </DM.RadioItem>
  );
}

export function DropdownMenuLabel({ className, ...props }: ComponentProps<typeof DM.Label>) {
  return (
    <DM.Label
      className={cn("px-2 pt-1.5 pb-1 text-overline text-tertiary uppercase", className)}
      {...props}
    />
  );
}

export function DropdownMenuSeparator({
  className,
  ...props
}: ComponentProps<typeof DM.Separator>) {
  return <DM.Separator className={cn("my-1 h-px bg-subtle", className)} {...props} />;
}
