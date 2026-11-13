import {
  Activity,
  Box,
  Check,
  Globe,
  HardDrive,
  Link2,
  Lock,
  Server,
  X,
  Zap,
  type LucideIcon,
} from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import type { ReactNode } from "react";
import { Logo } from "@/components/bc/logo";
import { SeverityBadge, type BadgeSeverity } from "@/components/bc/severity-badge";
import { Button } from "@/components/ui/button";
import { formatMoney } from "@/lib/money";
import { cn } from "@/lib/utils";

export const metadata: Metadata = {
  title: { absolute: "BurnCheck: find what is burning your AWS credits" },
};

/** Optional public repo link; hidden when not configured. */
const SOURCE_URL = process.env.NEXT_PUBLIC_SOURCE_URL;

const usd = (cents: number) => formatMoney(cents, "USD");

// Illustrative figures (us-east-1 on-demand, 730 h/month), all in integer cents.
const PREVIEW_REGIONS = [
  { region: "us-east-1", findings: 5, cents: 14000, fill: 100, bar: "bg-ember" },
  { region: "ap-south-1", findings: 2, cents: 845, fill: 8, bar: "bg-amber" },
  { region: "15 regions", findings: 0, cents: 0, fill: 1, bar: "bg-mint" },
];

const PREVIEW_FINDINGS: { severity: BadgeSeverity; title: string; id: string; cents: number }[] = [
  {
    severity: "high",
    title: "EKS cluster control plane running",
    id: "eks-workshop-demo",
    cents: 7300,
  },
  { severity: "high", title: "NAT gateway running", id: "nat-0f3a91c2d7", cents: 3300 },
  { severity: "medium", title: "Idle Elastic IP", id: "eipalloc-04e8a1d3", cents: 369 },
];

const CATCHES: { icon: LucideIcon; name: string; cents: number; why: string }[] = [
  {
    icon: Box,
    name: "EKS control plane",
    cents: 7300,
    why: "Billed per hour from the moment the cluster exists, even with no nodes.",
  },
  {
    icon: Globe,
    name: "NAT gateway",
    cents: 3285,
    why: "Created quietly by VPC wizards and eksctl. Billed whether or not traffic flows.",
  },
  {
    icon: Server,
    name: "Forgotten EC2 t3.medium",
    cents: 3037,
    why: "Left running after a workshop in a region you stopped looking at.",
  },
  {
    icon: Activity,
    name: "Application Load Balancer",
    cents: 1643,
    why: "Stays behind when the Kubernetes service is not deleted first.",
  },
  {
    icon: HardDrive,
    name: "Unattached 100 GB gp3 volume",
    cents: 800,
    why: "Survives the instance it belonged to.",
  },
  {
    icon: Link2,
    name: "Idle Elastic IP",
    cents: 365,
    why: "Free while attached. Billed the hour it is not.",
  },
];

// The permission count is deliberately not in this copy: CLAUDE.md rule 1 says it must be
// read from templates/burncheck-readonly.yaml at build time (prompt 8 adds that).
const STEPS = [
  {
    n: "01",
    title: "Connect read-only",
    body: "One CloudFormation click creates a role with list and describe actions only. No access keys, nothing to install.",
  },
  {
    n: "02",
    title: "Scan every region",
    body: "26 checks run in parallel across 17 regions: security, billing setup, credit burners and strange-region activity.",
  },
  {
    n: "03",
    title: "Fix and re-check",
    body: "Each finding opens the exact resource in the AWS console. Re-check just that finding and watch it move to Fixed.",
  },
];

const CAN = [
  "List and describe resources in every region",
  "Read billing setup and credits remaining",
  "See IAM users, MFA status and key age",
];
const CANNOT = [
  "Create, change or delete anything",
  "Read files in S3 or rows in a database",
  "See passwords or secret keys",
];

function SectionHeading({ eyebrow, title }: { eyebrow: string; title: string }) {
  return (
    <div className="flex flex-col gap-2">
      <p className="text-overline text-ember-text uppercase">{eyebrow}</p>
      <h2 className="text-heading-l text-primary">{title}</h2>
    </div>
  );
}

function Section({
  id,
  children,
  className,
}: {
  id?: string;
  children: ReactNode;
  className?: string;
}) {
  return (
    <section id={id} className={cn("scroll-mt-16 border-t border-subtle px-20 py-16", className)}>
      {children}
    </section>
  );
}

function ReportPreview() {
  return (
    <figure
      aria-label="Example scan report"
      className="flex min-w-0 flex-1 flex-col overflow-hidden rounded-card border border-subtle bg-surface"
    >
      <div className="flex items-center justify-between px-4 py-3">
        <div className="flex items-center gap-2">
          <span className="text-label-m text-primary">Scan report</span>
          <span className="num text-mono-s text-tertiary">student-personal</span>
        </div>
        <span className="num text-mono-s text-tertiary">17 regions · 9.4 s</span>
      </div>
      <ul className="border-y border-subtle">
        {PREVIEW_REGIONS.map((r) => (
          <li key={r.region} className="flex items-center gap-3.5 px-4 py-[9px]">
            <Check aria-hidden size={13} strokeWidth={2} className="text-mint" />
            <span className="w-28 num text-mono-s text-primary">{r.region}</span>
            <span className="w-[84px] num text-mono-s text-secondary">{r.findings} findings</span>
            <span className="h-1 w-[150px] overflow-hidden rounded-pill bg-inset">
              <span
                className={cn("block h-1 rounded-pill", r.bar)}
                style={{ width: `${r.fill}%` }}
              />
            </span>
            <span className="flex-1" />
            {r.cents > 0 ? (
              <span className="num text-mono-s text-primary">{usd(r.cents)}</span>
            ) : (
              <span className="num text-mono-s text-mint-text">clean</span>
            )}
          </li>
        ))}
      </ul>
      <ul>
        {PREVIEW_FINDINGS.map((f) => (
          <li key={f.id} className="flex items-center gap-3.5 border-b border-subtle px-4 py-2.5">
            <span className="w-[78px]">
              <SeverityBadge severity={f.severity} />
            </span>
            <span className="flex min-w-0 flex-1 flex-col">
              <span className="text-label-m text-primary">{f.title}</span>
              <span className="num text-mono-s text-blue-text">{f.id}</span>
            </span>
            <span className="num text-mono-m text-primary">{usd(f.cents)}</span>
          </li>
        ))}
      </ul>
      <figcaption className="flex items-center justify-between bg-inset px-4 py-3.5">
        <span className="flex items-end gap-2">
          <span className="num text-mono-l text-primary">{usd(14815)}</span>
          <span className="pb-1 num text-mono-m text-tertiary">/mo burning</span>
        </span>
        <span className="flex items-center gap-[7px] text-label-s text-amber-text">
          <span aria-hidden className="size-1.5 rounded-full bg-amber" />
          Credits gone by Dec 10
        </span>
      </figcaption>
    </figure>
  );
}

export default function Landing() {
  return (
    <div className="min-h-screen min-w-[1280px] bg-canvas">
      <header className="sticky top-0 z-30 flex h-16 items-center justify-between border-b border-subtle bg-canvas px-20">
        <div className="flex items-center gap-10">
          <Link href="/" aria-label="BurnCheck home" className="rounded-button">
            <Logo />
          </Link>
          <nav aria-label="Primary" className="flex gap-[26px] text-label-m text-secondary">
            <a href="#how" className="hover:text-primary">
              How it works
            </a>
            <a href="#checks" className="hover:text-primary">
              Checks
            </a>
            <a href="#security" className="hover:text-primary">
              Security
            </a>
          </nav>
        </div>
        <div className="flex items-center gap-[18px]">
          {SOURCE_URL ? (
            <a
              href={SOURCE_URL}
              target="_blank"
              rel="noreferrer"
              className="text-label-m text-secondary hover:text-primary"
            >
              Scanner source on GitHub
            </a>
          ) : null}
          <Button asChild variant="secondary">
            <Link href="/signin">Sign in</Link>
          </Button>
        </div>
      </header>

      <main>
        <section className="flex items-center gap-16 px-20 py-[72px]">
          <div className="flex w-[540px] shrink-0 flex-col gap-6">
            <p className="flex items-center gap-2 self-start rounded-pill border border-strong px-2.5 py-[5px] text-label-s text-secondary">
              <span aria-hidden className="size-1.5 rounded-full bg-mint" />
              Built for AWS Free plan and credit accounts
            </p>
            <h1 className="text-display-xl text-primary">Find what is burning your AWS credits.</h1>
            <p className="w-[520px] text-[17px] leading-[27px] text-secondary">
              BurnCheck scans all 17 regions with a read-only role, prices every running resource in
              USD per month, and shows you exactly how to delete it.
            </p>
            <div className="flex gap-3 pt-1">
              <Button asChild variant="primary" size="lg">
                <Link href="/signin?next=/connect">
                  <Zap aria-hidden className="size-[18px]!" strokeWidth={1.75} />
                  Scan my AWS account
                </Link>
              </Button>
              <Button asChild variant="secondary" size="lg">
                <a href="#security">View the read-only policy</a>
              </Button>
            </div>
            <p className="flex items-center gap-2 font-mono text-mono-s text-tertiary">
              <Lock aria-hidden size={13} strokeWidth={1.75} />
              Read-only · 15-minute sessions · delete the stack to revoke
            </p>
          </div>
          <ReportPreview />
        </section>

        <Section id="checks" className="flex flex-col gap-7">
          <SectionHeading
            eyebrow="What it catches"
            title="The resources tutorials forget to mention"
          />
          <ul className="grid grid-cols-3 overflow-hidden rounded-card border border-subtle bg-surface">
            {CATCHES.map((c, i) => (
              <li
                key={c.name}
                className={cn(
                  "flex flex-col gap-2 border-subtle p-[22px]",
                  i % 3 !== 2 && "border-r",
                  i < 3 && "border-b",
                )}
              >
                <span className="flex items-center gap-2 text-label-m text-primary">
                  <c.icon aria-hidden size={16} strokeWidth={1.75} className="text-tertiary" />
                  {c.name}
                </span>
                <span className="flex items-end gap-1.5">
                  <span className="num text-mono-l text-primary">{usd(c.cents)}</span>
                  <span className="pb-1 num text-mono-m text-tertiary">/mo</span>
                </span>
                <span className="text-body-s text-tertiary">{c.why}</span>
              </li>
            ))}
          </ul>
          <p className="text-body-s text-tertiary">
            us-east-1 on-demand prices at 730 hours a month. Estimates, not a bill.
          </p>
        </Section>

        <Section id="how" className="flex flex-col gap-7">
          <SectionHeading eyebrow="How it works" title="Three minutes to your first report" />
          <ol className="grid grid-cols-3">
            {STEPS.map((s, i) => (
              <li
                key={s.n}
                className={cn(
                  "flex flex-col gap-2.5",
                  i > 0 && "border-l border-subtle pl-10",
                  i < 2 && "pr-10",
                )}
              >
                <span className="num text-mono-m text-ember-text">{s.n}</span>
                <h3 className="text-heading-m text-primary">{s.title}</h3>
                <p className="text-body-m text-secondary">{s.body}</p>
              </li>
            ))}
          </ol>
        </Section>

        <Section id="security" className="flex items-start gap-16">
          <div className="flex w-[380px] shrink-0 flex-col gap-3">
            <SectionHeading eyebrow="Security" title="Built to be safe to connect" />
            <p className="text-body-m text-secondary">
              The scanner and the role template are open source. Every scan shows up in your own
              CloudTrail.
            </p>
          </div>
          <div className="grid flex-1 grid-cols-2 overflow-hidden rounded-card border border-subtle bg-surface">
            {[
              { heading: "BurnCheck can", items: CAN, icon: Check, tone: "text-mint" },
              { heading: "BurnCheck can never", items: CANNOT, icon: X, tone: "text-red" },
            ].map((col, i) => (
              <div
                key={col.heading}
                className={cn("flex flex-col gap-3.5 p-6", i === 0 && "border-r border-subtle")}
              >
                <h3 className="text-overline text-tertiary uppercase">{col.heading}</h3>
                <ul className="flex flex-col gap-3.5">
                  {col.items.map((item) => (
                    <li key={item} className="flex items-center gap-2.5 text-body-m text-primary">
                      <col.icon aria-hidden size={14} strokeWidth={2} className={col.tone} />
                      {item}
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        </Section>
      </main>

      <footer className="flex items-center justify-between border-t border-subtle px-20 py-7 text-body-s">
        <p className="text-tertiary">
          An independent student project. Not affiliated with Amazon Web Services.
        </p>
        {/* Privacy and Terms pages are built in prompt 16 (pre-launch checklist). */}
        <nav aria-label="Footer" className="flex gap-6 text-secondary">
          <a href="#security" className="hover:text-primary">
            Security
          </a>
        </nav>
      </footer>
    </div>
  );
}
