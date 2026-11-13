import { Construction } from "lucide-react";
import { EmptyState } from "@/components/bc/empty-state";

/** Temporary page body for routes built in later prompts (PROMPTS.md 4 and 5). */
export function PagePlaceholder({ title, prompt }: { title: string; prompt: 4 | 5 }) {
  return (
    <>
      <h1 className="text-heading-l text-primary">{title}</h1>
      <EmptyState
        icon={Construction}
        title={`${title} arrives in the next build step`}
        description={`This screen is built in PROMPTS.md prompt ${prompt}. The shell, Quick Ask and theme already work here.`}
      />
    </>
  );
}
