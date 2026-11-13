"use client";

import { ArrowDown, ArrowUp, ChevronsUpDown } from "lucide-react";
import { useMemo, useState, type ReactNode } from "react";
import { cn } from "@/lib/utils";

export interface Column<T> {
  id: string;
  header: string;
  cell: (row: T) => ReactNode;
  /** Provide to make the column sortable. */
  sortValue?: (row: T) => string | number;
  align?: "left" | "right";
  /** Mono + tabular-nums for numbers, money, ids, regions. */
  numeric?: boolean;
  className?: string;
}

export type SortState = { id: string; dir: "asc" | "desc" } | null;

/**
 * Dense table with keyboard-accessible sortable headers. Sorting is client-side over the
 * rows it is given; pass `sort` + `onSortChange` to control it (e.g. server-side sorting).
 */
export function DataTable<T>({
  columns,
  rows,
  rowKey,
  caption,
  onRowClick,
  sort: controlledSort,
  onSortChange,
  defaultSort = null,
  className,
}: {
  columns: Column<T>[];
  rows: readonly T[];
  rowKey: (row: T) => string;
  caption: string;
  onRowClick?: (row: T) => void;
  sort?: SortState;
  onSortChange?: (sort: SortState) => void;
  defaultSort?: SortState;
  className?: string;
}) {
  const [internalSort, setInternalSort] = useState<SortState>(defaultSort);
  const sort = controlledSort === undefined ? internalSort : controlledSort;

  const sorted = useMemo(() => {
    if (!sort || onSortChange) return rows;
    const col = columns.find((c) => c.id === sort.id);
    if (!col?.sortValue) return rows;
    const get = col.sortValue;
    const factor = sort.dir === "asc" ? 1 : -1;
    return [...rows].sort((a, b) => {
      const va = get(a);
      const vb = get(b);
      if (typeof va === "number" && typeof vb === "number") return (va - vb) * factor;
      return String(va).localeCompare(String(vb)) * factor;
    });
  }, [rows, columns, sort, onSortChange]);

  function toggle(id: string) {
    const next: SortState =
      sort?.id === id ? (sort.dir === "desc" ? { id, dir: "asc" } : null) : { id, dir: "desc" };
    if (onSortChange) onSortChange(next);
    else setInternalSort(next);
  }

  return (
    <div className={cn("overflow-x-auto rounded-card border border-subtle bg-surface", className)}>
      <table className="w-full border-collapse text-body-s">
        <caption className="sr-only">{caption}</caption>
        <thead>
          <tr className="border-b border-subtle">
            {columns.map((c) => {
              const active = sort?.id === c.id;
              const ariaSort = active
                ? sort.dir === "asc"
                  ? "ascending"
                  : "descending"
                : undefined;
              const Icon = active ? (sort.dir === "asc" ? ArrowUp : ArrowDown) : ChevronsUpDown;
              return (
                <th
                  key={c.id}
                  scope="col"
                  aria-sort={ariaSort}
                  className={cn(
                    "px-4 py-2.5 text-overline font-medium whitespace-nowrap text-tertiary uppercase",
                    c.align === "right" ? "text-right" : "text-left",
                    c.className,
                  )}
                >
                  {c.sortValue ? (
                    <button
                      type="button"
                      onClick={() => toggle(c.id)}
                      className={cn(
                        "inline-flex cursor-pointer items-center gap-1 uppercase hover:text-secondary",
                        active && "text-secondary",
                      )}
                    >
                      {c.header}
                      <Icon aria-hidden size={12} strokeWidth={1.75} />
                    </button>
                  ) : (
                    c.header
                  )}
                </th>
              );
            })}
          </tr>
        </thead>
        <tbody>
          {sorted.map((row) => (
            <tr
              key={rowKey(row)}
              onClick={onRowClick ? () => onRowClick(row) : undefined}
              className={cn(
                "border-b border-subtle last:border-b-0",
                onRowClick && "cursor-pointer hover:bg-raised",
              )}
            >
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
                  {c.cell(row)}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
