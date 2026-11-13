import { clsx, type ClassValue } from "clsx";
import { extendTailwindMerge } from "tailwind-merge";

// Teach tailwind-merge our custom type scale so `text-label-m` (a size) doesn't get
// merged away by `text-primary` (a color).
const twMerge = extendTailwindMerge({
  extend: {
    classGroups: {
      "font-size": [
        {
          text: [
            "display-xl",
            "display-l",
            "heading-l",
            "heading-m",
            "heading-s",
            "body-m",
            "body-s",
            "label-m",
            "label-s",
            "overline",
            "mono-xl",
            "mono-l",
            "mono-m",
            "mono-s",
          ],
        },
      ],
    },
  },
});

export function cn(...inputs: ClassValue[]): string {
  return twMerge(clsx(inputs));
}
