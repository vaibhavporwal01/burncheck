import { cva, type VariantProps } from "class-variance-authority";
import { Slot } from "radix-ui";
import type { ComponentProps } from "react";
import { cn } from "@/lib/utils";

/** Figma 3:164 to 3:194. Sizes and padding from the Components page. */
export const buttonVariants = cva(
  "inline-flex shrink-0 cursor-pointer items-center justify-center gap-2 whitespace-nowrap transition-[background-color,border-color,filter] disabled:pointer-events-none disabled:opacity-50 [&_svg]:size-4 [&_svg]:shrink-0",
  {
    variants: {
      variant: {
        primary: "bg-ember text-on-brand hover:brightness-110",
        secondary: "border border-strong bg-raised text-primary hover:bg-inset",
        ghost: "text-secondary hover:bg-raised hover:text-primary",
        // DESIGN.md 2: mint/solid with text/on-brand. Only for "I fixed it, re-check" and savings.
        mint: "bg-mint text-on-brand hover:brightness-110",
        danger: "bg-red-soft text-red-text hover:brightness-110",
      },
      size: {
        md: "rounded-button px-3.5 py-[9px] text-label-m",
        lg: "rounded-button-l px-[22px] py-[13px] text-heading-s",
        icon: "size-9 rounded-button",
      },
    },
    defaultVariants: { variant: "secondary", size: "md" },
  },
);

export type ButtonProps = ComponentProps<"button"> &
  VariantProps<typeof buttonVariants> & {
    /** Render the child element (e.g. a Next.js Link) with button styles. */
    asChild?: boolean;
  };

export function Button({ className, variant, size, asChild = false, ...props }: ButtonProps) {
  const Comp = asChild ? Slot.Root : "button";
  return (
    <Comp
      data-slot="button"
      className={cn(buttonVariants({ variant, size }), className)}
      {...(asChild ? {} : { type: props.type ?? "button" })}
      {...props}
    />
  );
}
