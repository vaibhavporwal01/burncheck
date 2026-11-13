"use client";

import { X } from "lucide-react";
import { Dialog as D } from "radix-ui";
import type { ComponentProps, ReactNode } from "react";
import { cn } from "@/lib/utils";

export const Dialog = D.Root;
export const DialogTrigger = D.Trigger;
export const DialogClose = D.Close;

/** Centered dialog on a 55% scrim. bg/raised, card radius, shadow (dialogs may have one). */
export function DialogContent({
  className,
  children,
  title,
  description,
  ...props
}: ComponentProps<typeof D.Content> & { title: string; description?: ReactNode }) {
  return (
    <D.Portal>
      <D.Overlay className="fixed inset-0 z-50 bg-scrim" />
      <D.Content
        className={cn(
          "fixed top-1/2 left-1/2 z-50 flex w-[min(480px,calc(100vw-32px))] -translate-x-1/2 -translate-y-1/2 flex-col gap-4 rounded-card border border-subtle bg-raised p-6 shadow-float",
          className,
        )}
        {...(description ? {} : { "aria-describedby": undefined })}
        {...props}
      >
        <div className="flex items-start justify-between gap-4">
          <div className="flex flex-col gap-1">
            <D.Title className="text-heading-m text-primary">{title}</D.Title>
            {description ? (
              <D.Description className="text-body-s text-secondary">{description}</D.Description>
            ) : null}
          </div>
          <D.Close
            aria-label="Close"
            className="-m-1 cursor-pointer rounded-badge p-1 text-tertiary hover:bg-inset hover:text-primary"
          >
            <X aria-hidden size={16} strokeWidth={1.75} />
          </D.Close>
        </div>
        {children}
      </D.Content>
    </D.Portal>
  );
}

export function DialogFooter({ className, ...props }: ComponentProps<"div">) {
  return <div className={cn("flex justify-end gap-2 pt-2", className)} {...props} />;
}
