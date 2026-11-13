import type { Schemas } from "@/lib/api/client";
import { iso, LINK_ID, me } from "./fixtures";

/** Fixtures for prompt 5 screens: tutorial preview, act now, settings, admin. */

const DAY = 86_400_000;

export const PREVIEW_URL =
  "https://dev.to/aws-builders/deploy-microservices-on-eks-with-an-alb-4k2m";

/** Tutorial cost preview. Money from the pricing engine (here: fixed cents), never the model. */
export function buildPreview(sourceUrl: string | null): Schemas["TutorialPreview"] {
  const resources: Schemas["PreviewResource"][] = [
    {
      service: "eks",
      resourceType: "EKS cluster control plane",
      size: "Step 2 · eksctl create cluster",
      region: "us-east-1",
      count: 1,
      estimatedMonthlyCents: 7300,
    },
    {
      service: "ec2",
      resourceType: "EC2 worker nodes",
      size: "Step 2 · t3.medium node group",
      region: "us-east-1",
      count: 2,
      estimatedMonthlyCents: 6074,
      cheaperOption: {
        label: "One t3.small node · Enough for the demo services.",
        estimatedMonthlyCents: 1519,
      },
    },
    {
      service: "vpc",
      resourceType: "NAT gateway",
      size: "Step 2 · created by eksctl in a private VPC",
      region: "us-east-1",
      count: 1,
      estimatedMonthlyCents: 3285,
      cheaperOption: {
        label: "Use public subnets · Skips the NAT gateway. Fine for a lab.",
        estimatedMonthlyCents: 0,
      },
    },
    {
      service: "elb",
      resourceType: "Application Load Balancer",
      size: "Step 5 · Kubernetes ingress",
      region: "us-east-1",
      count: 1,
      estimatedMonthlyCents: 1643,
    },
    {
      service: "ebs",
      resourceType: "EBS gp3 volumes",
      size: "Step 2 · 20 GB root volume per node",
      region: "us-east-1",
      count: 2,
      estimatedMonthlyCents: 321,
      estimatedMonthlyRange: { minCents: 321, maxCents: 642 },
    },
  ];
  return {
    id: crypto.randomUUID(),
    sourceUrl,
    title: "Deploy microservices on EKS with an ALB",
    resources,
    totalMonthlyCents: resources.reduce((t, r) => t + r.estimatedMonthlyCents, 0),
    confidence: "high",
    assumptions: [
      "Region us-east-1 (the tutorial's default)",
      "On-demand pricing",
      "730 hours per month",
    ],
    cleanupChecklist: [
      "Delete Kubernetes services (removes the ALB)",
      "Delete the node group",
      "Delete the EKS cluster",
      "Delete the NAT gateway",
      "Release the Elastic IP",
      "Delete leftover EBS volumes",
    ],
    createdAt: new Date().toISOString(),
  };
}

const step = (
  n: number,
  title: string,
  body: string,
  extra: Partial<Schemas["IncidentStep"]> = {},
) => ({
  id: `3e9b4d6f-0000-4000-8000-${String(n).padStart(12, "0")}`,
  order: n,
  title,
  body,
  done: false,
  ...extra,
});

export const INCIDENTS: Schemas["Incident"][] = [
  {
    id: "2d8a3c5e-0000-4000-8000-000000000001",
    linkId: LINK_ID,
    kind: "leaked_key",
    findingId: "0b6e1d3a-0000-4000-8000-000000000001",
    title: "Access key for IAM user deploy-bot was flagged as exposed",
    createdAt: iso(5 * 3_600_000),
    status: "open",
    steps: [
      step(
        1,
        "Deactivate the key",
        "Make the access key Inactive so it stops working immediately. Don't delete it yet: you may need it for the investigation.",
        {
          consolePath: "IAM › Users › deploy-bot › Security credentials",
          command:
            "aws iam update-access-key \\\n  --user-name deploy-bot \\\n  --access-key-id AKIA…7Q2F \\\n  --status Inactive",
        },
      ),
      step(
        2,
        "Review recent activity in CloudTrail",
        "Filter by the access key id for the last 24 hours. Look for RunInstances, CreateUser or CreateAccessKey calls you did not make.",
        {
          consolePath: "CloudTrail › Event history › Access key id",
        },
      ),
      step(
        3,
        "Delete unknown resources",
        "Check every region for instances, users and keys you don't recognise. Run Scan now when you are done to see what is left.",
      ),
      step(
        4,
        "Contact AWS Support",
        "Open a free Account and billing case. Ask them to review charges caused by the leaked key.",
        {
          consolePath: "Support Center › Create case › Account and billing",
        },
      ),
    ],
  },
];

export const SETTINGS: Schemas["Settings"] = {
  scanTime: "08:00",
  timezone: "Asia/Kolkata",
  quietHours: { start: "23:00", end: "07:00" },
  alerts: { push: true, email: true, minMonthlyCents: 500, runwayDays: [14, 7] },
  emailDigest: "weekly",
  displayCurrency: "USD",
  theme: "dark",
};

const others = [
  ["ananya.k@example.com", "ananya-lab", "ap-south", 3, 2],
  ["rohit.dev@example.com", "rohit-personal", "personal", 1, 1],
  ["meera.s@example.com", "meera-capstone", "project", 6, 2],
  ["arjun.p@example.com", null, "personal", 0, 1],
  ["sana.q@example.com", "sana-aws", "personal", 2, 3],
] as const;

export const ADMIN_USERS: Schemas["AdminUser"][] = [
  {
    uid: me.uid,
    email: me.email,
    createdAt: me.createdAt,
    lastActiveAt: iso(4 * 60_000),
    links: me.links,
  },
  ...others.map(([email, alias, , active, n], i) => ({
    uid: `mock-uid-${String(i + 2).padStart(4, "0")}`,
    email,
    createdAt: iso((20 - i * 3) * DAY),
    lastActiveAt: iso(active * DAY),
    links: Array.from({ length: n }, (_, j) => ({
      id: `5a6b7c8d-0000-4000-8000-${String(i * 10 + j).padStart(12, "0")}`,
      label: (["personal", "project", "team"] as const)[j]!,
      accountId: alias ? `30${i}1000${j}4${i}2${j}` : null,
      accountAlias: alias ? (j === 0 ? alias : `${alias}-${j + 1}`) : null,
      status: (alias ? "connected" : "pending") as Schemas["LinkStatus"],
    })),
  })),
];

export function buildAdminOverview(): Schemas["AdminOverview"] {
  return {
    userCount: ADMIN_USERS.length,
    linkCount: ADMIN_USERS.reduce((t, u) => t + u.links.length, 0),
    scanFailures: [
      {
        checkId: "burner.opensearch_serverless",
        region: "ap-southeast-3",
        count: 7,
        lastAt: iso(2 * 3_600_000),
      },
      { checkId: "security.public_s3", region: null, count: 3, lastAt: iso(9 * 3_600_000) },
      { checkId: "burner.sagemaker_endpoint", region: "me-central-1", count: 2, lastAt: iso(DAY) },
    ],
    aiSpend: Array.from({ length: 14 }, (_, i) => ({
      date: new Date(Date.now() - (13 - i) * DAY).toISOString().slice(0, 10),
      spendCents: [12, 18, 9, 22, 31, 27, 14, 19, 41, 38, 25, 29, 44, 36][i]!,
      capCents: 100,
      fallbackRate: [0, 0, 0, 0.05, 0.1, 0, 0, 0, 0.2, 0.15, 0, 0.05, 0.25, 0.1][i]!,
    })),
    killSwitch: { softEnabled: false, hardAttached: false, updatedAt: iso(30 * DAY) },
  };
}

export const SEED_WRONG_REPORTS: Schemas["WrongFindingReport"][] = [
  {
    id: "6c7d8e9f-0000-4000-8000-000000000001",
    checkId: "burner.ebs_unattached",
    region: "ap-south-1",
    note: "Volume is attached to a stopped instance, not unattached.",
    resourceName: null,
    status: "open",
    createdAt: iso(2 * DAY),
  },
  {
    id: "6c7d8e9f-0000-4000-8000-000000000002",
    checkId: "security.open_ssh",
    region: "us-east-1",
    note: null,
    resourceName: null,
    status: "open",
    createdAt: iso(5 * DAY),
  },
];
