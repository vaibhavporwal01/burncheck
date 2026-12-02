"use client";

import { ChevronDown, ChevronRight, Sparkles } from "lucide-react";
import { useState } from "react";
import type { Column } from "@/components/bc/data-table";
import { MoneyRange } from "@/components/bc/money-range";
import { costRange, sumRanges } from "@/lib/cost";
import type { Schemas } from "@/lib/api/client";
import { shortDate } from "@/lib/format";
import { cn } from "@/lib/utils";

type Resource = Schemas["Resource"];

const BASIS: Record<Schemas["Project"]["basis"], string> = {
  cloudformation_stack: "same CloudFormation stack",
  tags: "same tags",
  vpc: "same VPC",
  creation_time: "created together",
};

interface Group {
  id: string;
  name: string;
  explanation: string | null;
  basis: Schemas["Project"]["basis"] | null;
  createdAt: string | null;
  rows: Resource[];
}

/**
 * "Group by project": groups come from rules (stack, tags, VPC, creation time); the AI only
 * writes the name and one-line explanation (SPEC "AI features"). Rows are the filtered
 * inventory, so filters apply inside groups too.
 */
export function ProjectGroups({
  projects,
  rows,
  columns,
}: {
  projects: Schemas["Project"][];
  rows: Resource[];
  columns: Column<Resource>[];
}) {
  const [collapsed, setCollapsed] = useState<Set<string>>(new Set());

  const groups: Group[] = projects
    .map((p) => ({
      id: p.id,
      name: p.name,
      explanation: p.explanation,
      basis: p.basis,
      createdAt: p.createdAt,
      rows: rows.filter((r) => r.projectId === p.id),
    }))
    .filter((g) => g.rows.length > 0);
  const ungrouped = rows.filter((r) => !r.projectId || !projects.some((p) => p.id === r.projectId));
  if (ungrouped.length > 0) {
    groups.push({
      id: "ungrouped",
      name: "Not in a project",
      explanation: null,
      basis: null,
      createdAt: null,
      rows: ungrouped,
    });
  }

  function toggle(id: string) {
    setCollapsed((c) => {
      const n = new Set(c);
      if (n.has(id)) n.delete(id);
      else n.add(id);
      return n;
    });
  }

  return (
    <div className="overflow-x-auto rounded-card border border-subtle bg-surface">
      <table className="w-full border-collapse text-body-s">
        <caption className="sr-only">Inventory grouped by project</caption>
        <thead>
          <tr>
            {columns.map((c) => (
              <th
                key={c.id}
                scope="col"
                className={cn(
                  "px-4 py-2.5 text-overline font-medium whitespace-nowrap text-tertiary uppercase",
                  c.align === "right" ? "text-right" : "text-left",
                  c.className,
                )}
              >
                {c.header}
              </th>
            ))}
          </tr>
        </thead>
        {groups.map((g) => {
          const total = sumRanges(g.rows.map(costRange));
          const open = !collapsed.has(g.id);
          const Chevron = open ? ChevronDown : ChevronRight;
          return (
            <tbody key={g.id} aria-label={g.name}>
              <tr className="border-t border-subtle bg-inset">
                <th
                  scope="rowgroup"
                  colSpan={columns.length}
                  className="px-4 py-2 text-left font-normal"
                >
                  <div className="flex items-center gap-3">
                    <button
                      type="button"
                      aria-expanded={open}
                      onClick={() => toggle(g.id)}
                      className="flex min-w-0 flex-1 cursor-pointer items-center gap-2.5 text-left"
                    >
                      <Chevron
                        aria-hidden
                        size={14}
                        strokeWidth={1.75}
                        className="shrink-0 text-tertiary"
                      />
                      <span className="text-label-m text-primary">{g.name}</span>
                      <span className="truncate text-body-s text-tertiary">
                        {g.createdAt ? `Started ${shortDate(g.createdAt)} · ` : ""}
                        {g.rows.length} {g.rows.length === 1 ? "resource" : "resources"}
                        {g.basis ? ` · ${BASIS[g.basis]}` : ""}
                      </span>
                    </button>
                    <span className="num text-mono-m text-primary">
                      <MoneyRange cents={total.minCents} range={total} perMonth />
                    </span>
                  </div>
                  {g.explanation && open ? (
                    <p className="flex items-center gap-1.5 pt-1 pl-6 text-body-s text-tertiary">
                      <Sparkles aria-hidden size={12} strokeWidth={1.75} className="shrink-0" />
                      {g.explanation}
                    </p>
                  ) : null}
                </th>
              </tr>
              {open
                ? g.rows.map((r) => (
                    <tr key={r.id} className="border-t border-subtle">
                      {columns.map((c) => (
                        <td
                          key={c.id}
                          className={cn(
                            "px-4 py-2.5 text-primary",
                            c.align === "right" ? "text-right" : "text-left",
                            c.numeric && "num",
                            c.className,
                          )}
                        >
                          {c.cell(r)}
                        </td>
                      ))}
                    </tr>
                  ))
                : null}
            </tbody>
          );
        })}
      </table>
    </div>
  );
}
