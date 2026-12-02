"use client";

import { Check, ChevronDown, PackageSearch, Search, Sparkles, X } from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { DropdownMenu as DM } from "radix-ui";
import { useMemo, useState } from "react";
import { DataTable, type Column, type SortState } from "@/components/bc/data-table";
import { EmptyState } from "@/components/bc/empty-state";
import { MoneyRange } from "@/components/bc/money-range";
import { PageHeader } from "@/components/bc/page-header";
import { SeverityBadge } from "@/components/bc/severity-badge";
import { ErrorState, Loading, Skeleton } from "@/components/bc/states";
import { Button } from "@/components/ui/button";
import { DropdownMenuContent, DropdownMenuLabel } from "@/components/ui/dropdown-menu";
import type { Schemas } from "@/lib/api/client";
import { useFindings, useInventory, useProjects, type InventoryParams } from "@/lib/api/hooks";
import { ProjectGroups } from "./project-groups";
import { serviceIcon, serviceLabel } from "@/lib/aws/services";
import { ageShort } from "@/lib/format";
import { useRegionStore } from "@/lib/stores/region";
import { cn } from "@/lib/utils";

type Resource = Schemas["Resource"];
type ApiSort = NonNullable<InventoryParams["sort"]>;

const SEV_RANK = { critical: 0, high: 1, medium: 2, low: 3 } as const;

/** Map the table's sort state to the API's `sort` parameter. */
function toApiSort(s: SortState): ApiSort {
  if (!s) return "cost_desc";
  switch (s.id) {
    case "cost":
      return s.dir === "asc" ? "cost_asc" : "cost_desc";
    case "resource":
      return "name";
    case "service":
      return "service";
    case "region":
      return "region";
    case "age":
      return "newest";
    default:
      return "cost_desc";
  }
}

/** Multi-select filter chip (checkbox menu). */
function FilterMenu({
  label,
  options,
  selected,
  onChange,
  mono,
}: {
  label: string;
  options: { value: string; label: string }[];
  selected: string[];
  onChange: (next: string[]) => void;
  mono?: boolean;
}) {
  const summary =
    selected.length === 0
      ? "All"
      : selected.length === 1
        ? (options.find((o) => o.value === selected[0])?.label ?? selected[0])
        : `${selected.length} selected`;
  return (
    <DM.Root>
      <DM.Trigger
        aria-label={`${label} filter: ${summary}`}
        className={cn(
          "flex cursor-pointer items-center gap-1.5 rounded-[7px] border px-2.5 py-[4px] text-label-s",
          selected.length > 0
            ? "border-strong bg-raised text-primary"
            : "border-transparent text-secondary hover:text-primary",
        )}
      >
        {label}: {summary}
        <ChevronDown aria-hidden size={12} strokeWidth={1.75} />
      </DM.Trigger>
      <DropdownMenuContent align="start" className="max-h-[360px] w-[220px] overflow-y-auto">
        <DropdownMenuLabel>{label}</DropdownMenuLabel>
        {options.map((o) => (
          <DM.CheckboxItem
            key={o.value}
            checked={selected.includes(o.value)}
            onSelect={(e) => e.preventDefault()}
            onCheckedChange={(c) =>
              onChange(c ? [...selected, o.value] : selected.filter((v) => v !== o.value))
            }
            className="flex cursor-pointer items-center gap-2 rounded-badge px-2 py-1.5 outline-none select-none data-[highlighted]:bg-inset"
          >
            <span className="flex size-4 items-center justify-center rounded-[4px] border border-strong">
              <DM.ItemIndicator>
                <Check aria-hidden size={12} strokeWidth={2} />
              </DM.ItemIndicator>
            </span>
            <span className={mono ? "num text-mono-s" : undefined}>{o.label}</span>
          </DM.CheckboxItem>
        ))}
      </DropdownMenuContent>
    </DM.Root>
  );
}

export function InventoryScreen() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const q = searchParams.get("q") ?? "";
  const scope = useRegionStore((s) => s.region);
  const view = searchParams.get("view") === "projects" ? "projects" : "flat";
  const projects = useProjects();

  const [services, setServices] = useState<string[]>([]);
  const [regions, setRegions] = useState<string[]>([]);
  const [sort, setSort] = useState<SortState>({ id: "cost", dir: "desc" });
  const [qInput, setQInput] = useState(q);

  // The top-bar region scope applies unless the user picked regions here.
  const effectiveRegions = regions.length > 0 ? regions : scope ? [scope] : [];

  const inventory = useInventory({
    service: services,
    region: effectiveRegions,
    q: q || undefined,
    sort: toApiSort(sort),
  });
  const all = useInventory({ sort: "cost_desc" }); // filter options + header total
  const findings = useFindings({ status: ["open"] });

  const severityById = useMemo(() => {
    const m = new Map<string, Schemas["Severity"]>();
    for (const f of findings.data?.items ?? []) m.set(f.id, f.severity);
    return m;
  }, [findings.data]);

  function worstFinding(r: Resource) {
    let best: { id: string; sev: Schemas["Severity"] } | null = null;
    for (const id of r.openFindingIds) {
      const sev = severityById.get(id);
      if (sev && (!best || SEV_RANK[sev] < SEV_RANK[best.sev])) best = { id, sev };
    }
    return best;
  }

  const allItems = all.data?.pages.flatMap((p) => p.items) ?? [];
  const rows = inventory.data?.pages.flatMap((p) => p.items) ?? [];
  const first = inventory.data?.pages[0];
  const header = all.data?.pages[0];

  const serviceOptions = [...new Set(allItems.map((r) => r.service))]
    .sort()
    .map((s) => ({ value: s, label: serviceLabel(s) }));
  const regionOptions = [...new Set(allItems.map((r) => r.region).filter(Boolean) as string[])]
    .sort()
    .map((r) => ({ value: r, label: r }));

  const filtered = services.length > 0 || regions.length > 0 || !!q;

  function applySearch(next: string) {
    const params = new URLSearchParams(searchParams);
    if (next.trim()) params.set("q", next.trim());
    else params.delete("q");
    router.replace(`${pathname}${params.size ? `?${params}` : ""}`);
  }

  function setView(next: "projects" | "flat") {
    const params = new URLSearchParams(searchParams);
    if (next === "projects") params.set("view", "projects");
    else params.delete("view");
    router.replace(`${pathname}${params.size ? `?${params}` : ""}`);
  }

  function clearFilters() {
    setServices([]);
    setRegions([]);
    setQInput("");
    applySearch("");
  }

  const columns: Column<Resource>[] = [
    {
      id: "resource",
      header: "Resource",
      sortValue: (r) => r.name ?? r.awsResourceId,
      cell: (r) => {
        const Icon = serviceIcon(r.service);
        const worst = worstFinding(r);
        const name = (
          <span className="flex min-w-0 flex-col gap-px">
            {/* Names come from the scanned account: text only (CLAUDE.md rule 5). */}
            <span className="truncate text-label-m text-primary">{r.name ?? r.awsResourceId}</span>
            <span className="truncate num text-mono-s text-tertiary">{r.resourceType}</span>
          </span>
        );
        return (
          <span className="flex min-w-0 items-center gap-3">
            <Icon aria-hidden size={16} strokeWidth={1.75} className="shrink-0 text-tertiary" />
            {worst ? (
              <Link
                href={`/app/findings/${worst.id}`}
                className="min-w-0 rounded-badge hover:underline"
              >
                {name}
              </Link>
            ) : (
              name
            )}
          </span>
        );
      },
    },
    {
      id: "service",
      header: "Service",
      sortValue: (r) => r.service,
      className: "w-[110px]",
      cell: (r) => <span className="text-secondary">{serviceLabel(r.service)}</span>,
    },
    {
      id: "region",
      header: "Region",
      sortValue: (r) => r.region ?? "",
      className: "w-[110px]",
      numeric: true,
      cell: (r) => <span className="text-mono-s text-secondary">{r.region ?? "global"}</span>,
    },
    {
      id: "state",
      header: "State",
      className: "w-[130px]",
      cell: (r) => {
        const worst = worstFinding(r);
        const dot = !worst ? "bg-mint" : SEV_RANK[worst.sev] <= 1 ? "bg-ember" : "bg-amber";
        return (
          <span className="flex items-center gap-[7px] text-secondary">
            <span aria-hidden className={cn("size-1.5 rounded-full", dot)} />
            {r.state.charAt(0).toUpperCase() + r.state.slice(1)}
          </span>
        );
      },
    },
    {
      id: "age",
      header: "Age",
      sortValue: (r) => r.createdAt ?? "",
      className: "w-[64px]",
      numeric: true,
      cell: (r) => <span className="text-mono-s text-secondary">{ageShort(r.createdAt)}</span>,
    },
    {
      id: "cost",
      header: "$ / month",
      align: "right",
      sortValue: (r) => r.estimatedMonthlyCents,
      className: "w-[100px]",
      cell: (r) =>
        r.estimatedMonthlyCents > 0 ? (
          <MoneyRange
            cents={r.estimatedMonthlyCents}
            range={r.estimatedMonthlyRange}
            className="text-mono-m text-primary"
          />
        ) : (
          <span className="num text-mono-m text-tertiary">$0</span>
        ),
    },
    {
      id: "finding",
      header: "Finding",
      className: "w-[92px]",
      cell: (r) => {
        const worst = worstFinding(r);
        return worst ? (
          <SeverityBadge severity={worst.sev} />
        ) : (
          <span className="text-tertiary" aria-label="No finding">
            —
          </span>
        );
      },
    },
  ];

  return (
    <>
      <PageHeader
        title="Inventory"
        description="Every billable resource across all regions, with its estimated monthly cost."
        actions={
          header ? (
            <span className="flex items-end gap-2.5">
              <span className="flex items-end gap-1.5">
                <MoneyRange
                  cents={header.totalMonthlyCents}
                  range={header.totalMonthlyRange}
                  className="text-mono-l text-primary"
                />
                <span className="pb-1 num text-mono-m text-tertiary">/mo</span>
              </span>
              <span className="pb-1 text-body-s text-tertiary">{header.totalCount} resources</span>
            </span>
          ) : null
        }
      />

      <div className="flex items-center justify-between gap-4">
        <div className="flex items-center gap-2">
          <div
            role="radiogroup"
            aria-label="Group resources"
            className="inline-flex gap-0.5 rounded-[9px] border border-subtle bg-inset p-[3px]"
          >
            {(
              [
                ["projects", "By project"],
                ["flat", "Flat list"],
              ] as const
            ).map(([id, label]) => (
              <button
                key={id}
                type="button"
                role="radio"
                aria-checked={view === id}
                onClick={() => setView(id)}
                className={cn(
                  "cursor-pointer rounded-[7px] border px-2.5 py-[4px] text-label-s",
                  view === id
                    ? "border-strong bg-raised text-primary"
                    : "border-transparent text-secondary hover:text-primary",
                )}
              >
                {label}
              </button>
            ))}
          </div>
          <FilterMenu
            label="Service"
            options={serviceOptions}
            selected={services}
            onChange={setServices}
          />
          <FilterMenu
            label="Region"
            options={regionOptions}
            selected={regions.length > 0 ? regions : effectiveRegions}
            onChange={setRegions}
            mono
          />
          <form
            role="search"
            onSubmit={(e) => {
              e.preventDefault();
              applySearch(qInput);
            }}
            className="flex w-[240px] items-center gap-2 rounded-button border border-subtle bg-inset px-2.5 py-[3px] focus-within:border-strong"
          >
            <Search aria-hidden size={14} strokeWidth={1.75} className="shrink-0 text-tertiary" />
            <input
              type="search"
              value={qInput}
              onChange={(e) => setQInput(e.target.value)}
              onBlur={() => qInput !== q && applySearch(qInput)}
              placeholder="Filter by name or id"
              aria-label="Filter inventory by name or id"
              maxLength={128}
              className="min-w-0 flex-1 bg-transparent text-body-s text-primary outline-none placeholder:text-tertiary"
            />
          </form>
          {filtered ? (
            <Button variant="ghost" onClick={clearFilters}>
              <X aria-hidden strokeWidth={1.75} />
              Clear
            </Button>
          ) : null}
        </div>
        {first && filtered ? (
          <p className="text-body-s text-tertiary" aria-live="polite">
            {first.totalCount} match ·{" "}
            <MoneyRange cents={first.totalMonthlyCents} range={first.totalMonthlyRange} perMonth />
          </p>
        ) : null}
      </div>

      {inventory.isPending ? (
        <Loading label="Loading inventory">
          <div className="flex flex-col gap-px overflow-hidden rounded-card border border-subtle">
            {Array.from({ length: 8 }, (_, i) => (
              <Skeleton key={i} className="h-[52px] w-full rounded-none" />
            ))}
          </div>
        </Loading>
      ) : inventory.isError ? (
        <ErrorState
          what="your inventory"
          error={inventory.error}
          onRetry={() => void inventory.refetch()}
        />
      ) : rows.length === 0 ? (
        <EmptyState
          icon={PackageSearch}
          title={filtered ? "No resources match these filters" : "No billable resources found"}
          description={
            filtered
              ? "Try another service or region, or clear the filters."
              : "Your account looks empty. Nice and cheap."
          }
          action={
            filtered ? (
              <Button variant="secondary" onClick={clearFilters}>
                Clear filters
              </Button>
            ) : null
          }
        />
      ) : (
        <>
          {view === "projects" ? (
            <>
              <p className="flex items-center gap-1.5 text-body-s text-tertiary">
                <Sparkles aria-hidden size={14} strokeWidth={1.75} />
                Groups come from stacks, tags and creation time. Names are AI-written.
              </p>
              <ProjectGroups projects={projects.data?.items ?? []} rows={rows} columns={columns} />
            </>
          ) : (
            <DataTable
              caption="Inventory: billable resources"
              columns={columns}
              rows={rows}
              rowKey={(r) => r.id}
              sort={sort}
              onSortChange={(s) => setSort(s ?? { id: "cost", dir: "desc" })}
              className={cn(inventory.isPlaceholderData && "opacity-60")}
            />
          )}
          {inventory.hasNextPage ? (
            <Button
              variant="secondary"
              className="self-center"
              disabled={inventory.isFetchingNextPage}
              onClick={() => void inventory.fetchNextPage()}
            >
              {inventory.isFetchingNextPage ? "Loading…" : "Load more"}
            </Button>
          ) : null}
        </>
      )}
    </>
  );
}
