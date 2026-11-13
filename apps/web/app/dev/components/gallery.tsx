"use client";

import { Flame, Home, Inbox, Layers, ShieldCheck, Wallet } from "lucide-react";
import { CurrencyToggle } from "@/components/bc/currency-toggle";
import { DataTable, type Column } from "@/components/bc/data-table";
import { EmptyState } from "@/components/bc/empty-state";
import { Logo, Mark } from "@/components/bc/logo";
import { FxRateProvider, Money } from "@/components/bc/money";
import { NavItem } from "@/components/bc/nav-item";
import { SeverityBadge, type BadgeSeverity } from "@/components/bc/severity-badge";
import { StatCard } from "@/components/bc/stat-card";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogFooter,
  DialogTrigger,
} from "@/components/ui/dialog";
import { toast } from "@/components/ui/toast";
import { cn } from "@/lib/utils";

/** Demo rate for this page only; the app uses GET /fx/usd-inr. */
const DEMO_RATE = 84;

interface DemoRow {
  id: string;
  name: string;
  service: string;
  region: string;
  severity: BadgeSeverity;
  monthlyCents: number;
}

const ROWS: DemoRow[] = [
  {
    id: "1",
    name: "nat-0a1b2c3d",
    service: "VPC",
    region: "ap-south-1",
    severity: "high",
    monthlyCents: 3285,
  },
  {
    id: "2",
    name: "i-0f9e8d7c6b",
    service: "EC2",
    region: "us-east-1",
    severity: "medium",
    monthlyCents: 845,
  },
  {
    id: "3",
    name: "demo-search",
    service: "OpenSearch",
    region: "eu-west-1",
    severity: "critical",
    monthlyCents: 14833,
  },
  {
    id: "4",
    name: "vol-0123abcd",
    service: "EBS",
    region: "ap-south-1",
    severity: "low",
    monthlyCents: 48,
  },
];

const COLUMNS: Column<DemoRow>[] = [
  { id: "name", header: "Resource", cell: (r) => r.name, sortValue: (r) => r.name, numeric: true },
  { id: "service", header: "Service", cell: (r) => r.service, sortValue: (r) => r.service },
  {
    id: "region",
    header: "Region",
    cell: (r) => r.region,
    sortValue: (r) => r.region,
    numeric: true,
  },
  { id: "severity", header: "Severity", cell: (r) => <SeverityBadge severity={r.severity} /> },
  {
    id: "cost",
    header: "Cost / mo",
    align: "right",
    cell: (r) => <Money cents={r.monthlyCents} perMonth />,
    sortValue: (r) => r.monthlyCents,
  },
];

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="flex flex-col gap-4">
      <h2 className="text-overline text-tertiary uppercase">{title}</h2>
      {children}
    </section>
  );
}

export function Gallery({ theme }: { theme: "dark" | "light" }) {
  return (
    <FxRateProvider rate={DEMO_RATE}>
      <div
        className={cn(theme, "flex flex-col gap-10 bg-canvas p-8 text-primary")}
        data-testid={`gallery-${theme}`}
      >
        <h1 className="text-heading-l">{theme === "dark" ? "Dark" : "Light"} theme</h1>

        <Section title="Brand">
          <div className="flex items-center gap-8">
            <Logo />
            <Mark size={40} />
          </div>
        </Section>

        <Section title="Buttons">
          <div className="flex flex-wrap items-center gap-5">
            <Button variant="primary">Scan now</Button>
            <Button variant="primary" size="lg">
              Scan my AWS account
            </Button>
            <Button variant="secondary">Open in AWS</Button>
            <Button variant="secondary" size="lg">
              See how it works
            </Button>
            <Button variant="ghost">Mark as expected</Button>
            <Button variant="mint">I fixed it, re-check</Button>
            <Button variant="danger">Disconnect</Button>
            <Button variant="primary" disabled>
              Disabled
            </Button>
          </div>
        </Section>

        <Section title="Severity badges">
          <div className="flex items-center gap-4">
            {(["critical", "high", "medium", "low", "fixed"] as const).map((s) => (
              <SeverityBadge key={s} severity={s} />
            ))}
          </div>
        </Section>

        <Section title="Navigation">
          <div className="flex w-[216px] flex-col gap-1">
            <NavItem href="#" icon={Home} label="Home" active />
            <NavItem href="#" icon={Layers} label="Inventory" />
          </div>
        </Section>

        <Section title="Currency toggle and money">
          <div className="flex flex-wrap items-center gap-6">
            <CurrencyToggle />
            <span className="text-body-s text-secondary">
              Tile <Money cents={14833} /> · small <Money cents={845} /> · balance{" "}
              <Money cents={14218} balance /> · per month <Money cents={3300} perMonth />
            </span>
          </div>
        </Section>

        <Section title="Stat cards">
          <div className="grid grid-cols-3 gap-4">
            <StatCard
              label="Burn"
              icon={Flame}
              tone="ember"
              value={<Money cents={14833} perMonth />}
              hint="4 resources across 3 regions"
            />
            <StatCard
              label="Credits left"
              icon={Wallet}
              value={<Money cents={14218} balance />}
              hint="Runs out in 29 days"
            />
            <StatCard
              label="Score"
              icon={ShieldCheck}
              tone="mint"
              value="92/100"
              hint="Up 6 this week"
            />
          </div>
        </Section>

        <Section title="Data table">
          <DataTable
            caption="Demo resources"
            columns={COLUMNS}
            rows={ROWS}
            rowKey={(r) => r.id}
            defaultSort={{ id: "cost", dir: "desc" }}
          />
        </Section>

        <Section title="Empty state">
          <EmptyState
            icon={Inbox}
            title="Nothing burning"
            description="All clean. We'll keep watching daily."
            action={<Button variant="secondary">Run a scan</Button>}
          />
        </Section>

        <Section title="Toast and dialog">
          <div className="flex gap-4">
            <Button
              variant="secondary"
              onClick={() => toast.success("Re-check passed", { description: "Moved to Fixed." })}
            >
              Show toast
            </Button>
            <Dialog>
              <DialogTrigger asChild>
                <Button variant="secondary">Open dialog</Button>
              </DialogTrigger>
              <DialogContent
                title="Mark as expected"
                description="Tell us why this resource should keep running."
              >
                <DialogFooter>
                  <DialogClose asChild>
                    <Button variant="ghost">Cancel</Button>
                  </DialogClose>
                  <DialogClose asChild>
                    <Button variant="primary">Save</Button>
                  </DialogClose>
                </DialogFooter>
              </DialogContent>
            </Dialog>
          </div>
        </Section>
      </div>
    </FxRateProvider>
  );
}
