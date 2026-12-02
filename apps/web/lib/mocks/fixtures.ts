import type { Schemas } from "@/lib/api/client";
import { NAT_RANGE } from "./ranges";

/** Placeholder scanner role (AWS documentation account id). */
export const MOCK_SCANNER_ROLE_ARN = "arn:aws:iam::111122223333:role/burncheck-scanner";

/**
 * Realistic mock data for one student account, typed from api/openapi.yaml.
 * All money is integer USD cents. Timestamps are relative to module load so the UI
 * reads naturally ("scanned 4 min ago", "first seen 9 days ago").
 *
 * Totals are consistent: open burner findings and inventory both sum to $148.37/mo.
 */

type Finding = Schemas["Finding"];
type Resource = Schemas["Resource"];

const NOW = Date.now();
const MIN = 60_000;
const DAY = 86_400_000;
export const iso = (msAgo: number) => new Date(NOW - msAgo).toISOString();
const isoDate = (msFromNow: number) => new Date(NOW + msFromNow).toISOString().slice(0, 10);

export const LINK_ID = "4f8a2c1e-7b3d-4e9a-9c2f-1a6b8d0e3f57";
export const LINK_ID_2 = "4f8a2c1e-7b3d-4e9a-9c2f-1a6b8d0e3f58";
export const SCAN_ID = "6d2b9f4e-1c3a-4b5d-8e7f-9a0b1c2d3e4f";
export const REPORT_ID = "7e3c0a5f-2d4b-4c6e-9f8a-0b1c2d3e4f50";
export const PROJECT_EKS = "8f4d1b6a-3e5c-4d7f-a09b-1c2d3e4f5061";
export const PROJECT_RESUME = "9a5e2c7b-4f6d-4e8a-b1ac-2d3e4f506172";

const id = (prefix: string, n: number) => `${prefix}-0000-4000-8000-${String(n).padStart(12, "0")}`;
const fid = (n: number) => id("0b6e1d3a", n);
const rid = (n: number) => id("1c7f2e4b", n);

export const ALIAS = "vaibhav-personal";

export const me: Schemas["Me"] = {
  uid: "mock-uid-0001",
  email: "student@example.com",
  displayName: "Vaibhav Porwal",
  photoUrl: null,
  isAdmin: true,
  createdAt: iso(40 * DAY),
  activeLinkId: LINK_ID,
  links: [
    {
      id: LINK_ID,
      label: "personal",
      accountId: "482100007731",
      accountAlias: ALIAS,
      status: "connected",
    },
    {
      id: LINK_ID_2,
      label: "project",
      accountId: "903400001186",
      accountAlias: "gbu-sbg-demo",
      status: "access_lost",
    },
  ],
};

/** Full link objects (GET /links). ExternalIds here are fake mock values. */
export const LINKS: Schemas["Link"][] = [
  {
    ...me.links[0]!,
    externalId: "mock-external-id-0000000000000000000000001",
    roleName: "BurnCheckReadOnly-7f3k2",
    scannerRoleArn: MOCK_SCANNER_ROLE_ARN,
    quickCreateUrl: "https://console.aws.amazon.com/cloudformation/home#/stacks/quickcreate",
    templateSha256: "a41f0e3b9c7d2e1f4a5b6c7d8e9f0a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d9c02",
    createdAt: iso(40 * DAY),
    lastScanAt: iso(4 * MIN),
    consecutiveFailures: 0,
  },
  {
    ...me.links[1]!,
    externalId: "mock-external-id-0000000000000000000000002",
    roleName: "BurnCheckReadOnly-2m8qd",
    scannerRoleArn: MOCK_SCANNER_ROLE_ARN,
    quickCreateUrl: "https://console.aws.amazon.com/cloudformation/home#/stacks/quickcreate",
    templateSha256: "a41f0e3b9c7d2e1f4a5b6c7d8e9f0a1b2c3d4e5f6a7b8c9d0e1f2a3b4c5d9c02",
    createdAt: iso(20 * DAY),
    lastScanAt: iso(3 * DAY),
    consecutiveFailures: 3,
  },
];

export const fxRate: Schemas["FxRate"] = {
  base: "USD",
  quote: "INR",
  rate: 84,
  date: isoDate(0),
  stale: false,
};

// ------------------------------------------------------------------ inventory

type R = Omit<Resource, "linkId" | "openFindingIds" | "estimatedMonthlyRange"> & {
  estimatedMonthlyRange?: Schemas["CentsRange"];
};

function res(
  n: number,
  service: string,
  resourceType: string,
  awsResourceId: string,
  name: string | null,
  region: string | null,
  state: string,
  cents: number,
  ageDays: number,
  projectId: string | null = null,
): R {
  return {
    id: rid(n),
    service,
    resourceType,
    awsResourceId,
    name,
    region,
    state,
    estimatedMonthlyCents: cents,
    projectId,
    createdAt: iso(ageDays * DAY + 3 * 60 * MIN),
  };
}

const RAW_RESOURCES: R[] = [
  // EKS workshop lab (CloudFormation stack eksctl-eks-workshop-demo)
  res(
    1,
    "eks",
    "cluster · Kubernetes 1.31",
    "eks-workshop-demo",
    "eks-workshop-demo",
    "us-east-1",
    "active",
    7300,
    9,
    PROJECT_EKS,
  ),
  {
    ...res(
      2,
      "vpc",
      "NAT gateway · vpc-09b1e2a4",
      "nat-0f3a91c2d7",
      null,
      "us-east-1",
      "available",
      NAT_RANGE.minCents,
      9,
      PROJECT_EKS,
    ),
    estimatedMonthlyRange: NAT_RANGE,
  },
  res(
    3,
    "ec2",
    "t3.medium · eks-node",
    "i-08c4e1b7a92f",
    "eks-node",
    "us-east-1",
    "running",
    3037,
    9,
    PROJECT_EKS,
  ),
  res(
    4,
    "eip",
    "Elastic IP · 3.214.88.17",
    "eipalloc-04e8a1d3",
    null,
    "us-east-1",
    "unattached",
    369,
    9,
    PROJECT_EKS,
  ),
  // Resume website (tag project=resume)
  res(
    5,
    "s3",
    "S3 bucket · 41 KB",
    "vaibhav-resume-site",
    "vaibhav-resume-site",
    "ap-south-1",
    "private",
    0,
    40,
    PROJECT_RESUME,
  ),
  res(
    6,
    "cloudfront",
    "CloudFront distribution",
    "E2QK7XA4MPL1",
    null,
    null,
    "deployed",
    0,
    40,
    PROJECT_RESUME,
  ),
  res(
    7,
    "acm",
    "ACM certificate",
    "vaibhavporwal.dev",
    "vaibhavporwal.dev",
    "us-east-1",
    "issued",
    0,
    40,
    PROJECT_RESUME,
  ),
  // Not in a project, but costing money
  res(
    8,
    "ebs",
    "100 GB gp3 · no attachment",
    "vol-0b72d19e4c",
    null,
    "ap-south-1",
    "available",
    798,
    23,
  ),
  res(
    9,
    "logs",
    "3 log groups · 1.2 GB",
    "/aws/lambda/*",
    null,
    "ap-south-1",
    "never expire",
    48,
    61,
  ),
  // Free-tier leftovers across 3 regions ($0/mo)
  ...[
    ["lambda", "Lambda function · python3.13", "resize-image", "ap-south-1", 32],
    ["lambda", "Lambda function · nodejs22.x", "contact-form", "ap-south-1", 38],
    ["lambda", "Lambda function · python3.13", "thumbnailer", "us-east-1", 12],
    ["lambda", "Lambda function · java21", "hello-snapstart", "us-east-1", 15],
    ["lambda", "Lambda function · nodejs22.x", "todo-api", "eu-west-1", 55],
    ["lambda", "Lambda function · python3.13", "ddb-stream-handler", "eu-west-1", 55],
    ["lambda", "Lambda function · python3.13", "cron-cleanup", "eu-west-1", 50],
    ["lambda", "Lambda function · nodejs22.x", "auth-callback", "ap-south-1", 20],
    ["dynamodb", "DynamoDB table · on-demand", "todos", "eu-west-1", 55],
    ["dynamodb", "DynamoDB table · on-demand", "contact-messages", "ap-south-1", 38],
    ["dynamodb", "DynamoDB table · on-demand", "sessions", "us-east-1", 14],
    ["dynamodb", "DynamoDB table · on-demand", "workshop-scores", "eu-west-1", 50],
    ["s3", "S3 bucket · 2.1 MB", "cdk-hnb659fds-assets-482100007731", "ap-south-1", 33],
    ["s3", "S3 bucket · 180 MB", "workshop-uploads-2026", "us-east-1", 12],
    ["s3", "S3 bucket · 4 KB", "terraform-state-demo", "eu-west-1", 58],
    ["s3", "S3 bucket · 12 MB", "image-resize-input", "ap-south-1", 32],
    ["s3", "S3 bucket · 9 MB", "image-resize-output", "ap-south-1", 32],
    ["s3", "S3 bucket · 1 KB", "todo-app-frontend", "eu-west-1", 55],
    ["sns", "SNS topic", "billing-alerts-draft", "us-east-1", 20],
    ["sns", "SNS topic", "contact-form-notify", "ap-south-1", 38],
    ["sqs", "SQS queue · standard", "image-jobs", "ap-south-1", 32],
    ["sqs", "SQS queue · DLQ", "image-jobs-dlq", "ap-south-1", 32],
    ["ecr", "ECR repository · 0 images", "workshop-app", "us-east-1", 9],
    ["ecr", "ECR repository · 2 images", "todo-api", "eu-west-1", 55],
    ["apigateway", "HTTP API", "todo-api", "eu-west-1", 55],
    ["apigateway", "HTTP API", "contact-form", "ap-south-1", 38],
    ["cognito", "Cognito user pool · 3 users", "todo-users", "eu-west-1", 55],
    ["lambda", "Lambda function · python3.13", "s3-event-logger", "us-east-1", 7],
    ["dynamodb", "DynamoDB table · on-demand", "image-metadata", "ap-south-1", 32],
    ["s3", "S3 bucket · 0 B", "eks-workshop-logs", "us-east-1", 9],
    ["lambda", "Lambda function · nodejs22.x", "pre-signup", "eu-west-1", 55],
  ].map(([svc, type, rid_, region, age], i) =>
    res(
      100 + i,
      svc as string,
      type as string,
      rid_ as string,
      rid_ as string,
      region as string,
      svc === "lambda" ? "active" : svc === "s3" ? "private" : "active",
      0,
      age as number,
    ),
  ),
];

// ------------------------------------------------------------------ findings

const HOUR_PRICE_NOTE: Record<string, string> = {
  eks: "$0.10 per hour for the control plane, with or without nodes",
  vpc: "$0.045 per hour, billed even when idle",
  ec2: "$0.0416 per hour on demand",
  eip: "$0.005 per hour while not attached",
  ebs: "$0.08 per GB-month whether or not it is attached",
  logs: "$0.03 per GB-month stored, forever",
};

function finding(
  n: number,
  f: Omit<
    Finding,
    | "id"
    | "linkId"
    | "scanId"
    | "lastSeenAt"
    | "fixedAt"
    | "snooze"
    | "consoleUrl"
    | "docUrl"
    | "status"
  > &
    Partial<Pick<Finding, "status" | "fixedAt" | "snooze" | "consoleUrl" | "docUrl">>,
): Finding {
  return {
    id: fid(n),
    linkId: LINK_ID,
    scanId: SCAN_ID,
    lastSeenAt: iso(4 * MIN),
    fixedAt: null,
    snooze: null,
    consoleUrl: null,
    docUrl: null,
    status: "open",
    ...f,
  };
}

const ref = (n: number): Schemas["ResourceRef"] => {
  const r = RAW_RESOURCES.find((x) => x.id === rid(n))!;
  return {
    resourceId: r.id,
    service: r.service,
    resourceType: r.resourceType,
    awsResourceId: r.awsResourceId,
    name: r.name,
    region: r.region,
  };
};

const globalRef = (
  service: string,
  resourceType: string,
  awsResourceId: string,
): Schemas["ResourceRef"] => ({
  resourceId: null,
  service,
  resourceType,
  awsResourceId,
  name: null,
  region: null,
});

export const FINDINGS: Finding[] = [
  finding(1, {
    checkId: "security.leaked_key_quarantine",
    title: "Access key flagged as exposed by AWS",
    category: "security",
    severity: "critical",
    region: null,
    resource: globalRef("iam", "IAM user access key", "iam:user/deploy-bot · AKIA…7Q2F"),
    estimatedMonthlyCents: 0,
    firstSeenAt: iso(5 * 60 * MIN),
    whatItIs:
      "AWS found this access key in a public place, such as a GitHub repository, and attached the AWSCompromisedKeyQuarantineV3 policy to the user.",
    whyItCosts:
      "Anyone holding the key can start resources in your account. Leaked keys are often used to mine crypto on large GPU instances within minutes, which can burn all your credits in a day.",
    evidence: [
      { label: "User", value: "deploy-bot" },
      { label: "Key", value: "AKIA…7Q2F" },
      { label: "Policy attached", value: "AWSCompromisedKeyQuarantineV3" },
    ],
    fixSteps: [
      {
        order: 1,
        kind: "console",
        title: "Deactivate the key",
        body: "Open the user's Security credentials tab and make the access key Inactive.",
        consolePath: "IAM › Users › deploy-bot › Security credentials",
      },
      {
        order: 2,
        kind: "console",
        title: "Review recent activity",
        body: "Look for events from this key that you did not make in the last 24 hours.",
        consolePath: "CloudTrail › Event history",
      },
      {
        order: 3,
        kind: "cli",
        title: "Deactivate from the CLI",
        body: "Use this if you prefer the CLI.",
        command:
          "aws iam update-access-key \\\n  --user-name deploy-bot \\\n  --access-key-id AKIA…7Q2F \\\n  --status Inactive",
      },
    ],
    consoleUrl:
      "https://console.aws.amazon.com/iam/home#/users/details/deploy-bot?section=security_credentials",
    docUrl: "https://docs.aws.amazon.com/IAM/latest/UserGuide/id_credentials_access-keys.html",
  }),
  finding(2, {
    checkId: "burner.eks_cluster",
    title: "EKS cluster control plane running",
    category: "burner",
    severity: "high",
    region: "us-east-1",
    resource: ref(1),
    estimatedMonthlyCents: 7300,
    firstSeenAt: iso(9 * DAY),
    whatItIs: "An Amazon EKS cluster: the managed Kubernetes control plane.",
    whyItCosts: `${HOUR_PRICE_NOTE.eks}. Workshops create one and the cleanup step is easy to miss. It also keeps its NAT gateway and nodes alive.`,
    evidence: [
      { label: "State", value: "ACTIVE" },
      { label: "Version", value: "1.31" },
      { label: "Stack", value: "eksctl-eks-workshop-demo-cluster" },
    ],
    fixSteps: [
      {
        order: 1,
        kind: "console",
        title: "Delete node groups first",
        body: "Delete every managed node group, then wait until they are gone.",
        consolePath: "EKS › Clusters › eks-workshop-demo › Compute",
      },
      {
        order: 2,
        kind: "console",
        title: "Delete the cluster",
        body: "Choose Delete cluster and confirm with the cluster name.",
        consolePath: "EKS › Clusters › eks-workshop-demo",
      },
      {
        order: 3,
        kind: "cli",
        title: "Or delete with eksctl",
        body: "eksctl also removes the VPC and NAT gateway it created.",
        command: "eksctl delete cluster \\\n  --name eks-workshop-demo \\\n  --region us-east-1",
      },
    ],
    consoleUrl:
      "https://us-east-1.console.aws.amazon.com/eks/home?region=us-east-1#/clusters/eks-workshop-demo",
    docUrl: "https://docs.aws.amazon.com/eks/latest/userguide/delete-cluster.html",
  }),
  finding(3, {
    checkId: "burner.nat_gateway",
    title: "NAT gateway running",
    category: "burner",
    severity: "high",
    region: "us-east-1",
    resource: ref(2),
    estimatedMonthlyCents: NAT_RANGE.minCents,
    estimatedMonthlyRange: NAT_RANGE,
    firstSeenAt: iso(9 * DAY),
    whatItIs: "A NAT gateway lets instances in private subnets reach the internet.",
    whyItCosts:
      "A NAT gateway is billed for every hour it exists, plus every GB that passes through it, whether or not anything is using it. Tutorials often create one for private subnets and never mention deleting it. This one has been running since your EKS workshop.",
    evidence: [
      { label: "State", value: "available" },
      { label: "VPC", value: "vpc-09b1e2a4" },
      { label: "Created by", value: "eksctl" },
    ],
    fixSteps: [
      {
        order: 1,
        kind: "console",
        title: "Check nothing needs it",
        body: "Private subnets that route 0.0.0.0/0 through this gateway will lose internet access.",
      },
      {
        order: 2,
        kind: "console",
        title: "Delete the NAT gateway",
        body: "Select nat-0f3a91c2d7 and choose Actions, then Delete NAT gateway.",
        consolePath: "VPC › NAT gateways",
      },
      {
        order: 3,
        kind: "console",
        title: "Release its Elastic IP",
        body: "An unattached Elastic IP is billed too.",
        consolePath: "VPC › Elastic IPs",
      },
      {
        order: 4,
        kind: "cli",
        title: "AWS CLI",
        body: "Same as steps 2 and 3.",
        command:
          "aws ec2 delete-nat-gateway \\\n  --nat-gateway-id nat-0f3a91c2d7 \\\n  --region us-east-1",
      },
    ],
    consoleUrl:
      "https://us-east-1.console.aws.amazon.com/vpcconsole/home?region=us-east-1#NatGatewayDetails:natGatewayId=nat-0f3a91c2d7",
    docUrl: "https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateway-pricing.html",
  }),
  finding(4, {
    checkId: "burner.ec2_running",
    title: "EC2 instance running for 9 days",
    category: "burner",
    severity: "high",
    region: "us-east-1",
    resource: ref(3),
    estimatedMonthlyCents: 3037,
    firstSeenAt: iso(9 * DAY),
    whatItIs: "An on-demand EC2 instance (t3.medium) that is part of the EKS node group.",
    whyItCosts: `${HOUR_PRICE_NOTE.ec2}, plus its EBS root volume. It runs 24 hours a day even if nobody uses it.`,
    evidence: [
      { label: "State", value: "running" },
      { label: "Type", value: "t3.medium" },
      { label: "Launched", value: "9 days ago" },
    ],
    fixSteps: [
      {
        order: 1,
        kind: "console",
        title: "Delete the node group",
        body: "This instance belongs to an EKS node group. Terminating it directly makes the group start a new one.",
        consolePath: "EKS › Clusters › eks-workshop-demo › Compute",
      },
      {
        order: 2,
        kind: "cli",
        title: "AWS CLI",
        body: "Only for instances that are not in a node group or Auto Scaling group.",
        command:
          "aws ec2 terminate-instances \\\n  --instance-ids i-08c4e1b7a92f \\\n  --region us-east-1",
      },
    ],
    consoleUrl:
      "https://us-east-1.console.aws.amazon.com/ec2/home?region=us-east-1#InstanceDetails:instanceId=i-08c4e1b7a92f",
    docUrl: "https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/terminating-instances.html",
  }),
  finding(5, {
    checkId: "security.root_mfa",
    title: "Root account has no MFA",
    category: "security",
    severity: "high",
    region: null,
    resource: globalRef("iam", "Root user", "root"),
    estimatedMonthlyCents: 0,
    firstSeenAt: iso(40 * DAY),
    whatItIs: "The root user can do anything in the account, including closing it.",
    whyItCosts:
      "Without MFA, a leaked root password gives full control, and any resources started with it are billed to you.",
    evidence: [{ label: "AccountMFAEnabled", value: "0" }],
    fixSteps: [
      {
        order: 1,
        kind: "console",
        title: "Sign in as root",
        body: "Use the root email and password, not an IAM user.",
      },
      {
        order: 2,
        kind: "console",
        title: "Assign an MFA device",
        body: "Choose Assign MFA device and follow the steps. An authenticator app is fine.",
        consolePath: "IAM › Security credentials › Multi-factor authentication",
      },
    ],
    consoleUrl: "https://console.aws.amazon.com/iam/home#/security_credentials",
    docUrl: "https://docs.aws.amazon.com/IAM/latest/UserGuide/enable-virt-mfa-for-root.html",
  }),
  finding(6, {
    checkId: "burner.ebs_unattached",
    title: "Unattached EBS volume",
    category: "burner",
    severity: "medium",
    region: "ap-south-1",
    resource: ref(8),
    estimatedMonthlyCents: 798,
    firstSeenAt: iso(23 * DAY),
    whatItIs: "A 100 GB gp3 volume that is not attached to any instance.",
    whyItCosts: `${HOUR_PRICE_NOTE.ebs}. Volumes often survive the instance they belonged to.`,
    evidence: [
      { label: "State", value: "available" },
      { label: "Size", value: "100 GB gp3" },
    ],
    fixSteps: [
      {
        order: 1,
        kind: "console",
        title: "Snapshot it if you need the data",
        body: "A snapshot of used blocks costs much less than the volume.",
        consolePath: "EC2 › Volumes › Actions › Create snapshot",
      },
      {
        order: 2,
        kind: "cli",
        title: "Delete the volume",
        body: "This cannot be undone.",
        command: "aws ec2 delete-volume \\\n  --volume-id vol-0b72d19e4c \\\n  --region ap-south-1",
      },
    ],
    consoleUrl:
      "https://ap-south-1.console.aws.amazon.com/ec2/home?region=ap-south-1#VolumeDetails:volumeId=vol-0b72d19e4c",
    docUrl: "https://docs.aws.amazon.com/ebs/latest/userguide/ebs-deleting-volume.html",
  }),
  finding(7, {
    checkId: "burner.eip_idle",
    title: "Idle Elastic IP",
    category: "burner",
    severity: "medium",
    region: "us-east-1",
    resource: ref(4),
    estimatedMonthlyCents: 369,
    firstSeenAt: iso(9 * DAY),
    whatItIs: "A public IPv4 address that is allocated but not attached to anything.",
    whyItCosts: `${HOUR_PRICE_NOTE.eip}. Every public IPv4 address is billed.`,
    evidence: [{ label: "Public IP", value: "3.214.88.17" }],
    fixSteps: [
      {
        order: 1,
        kind: "console",
        title: "Release the address",
        body: "Select it and choose Actions, then Release Elastic IP addresses.",
        consolePath: "VPC › Elastic IPs",
      },
      {
        order: 2,
        kind: "cli",
        title: "AWS CLI",
        body: "Release by allocation id.",
        command:
          "aws ec2 release-address \\\n  --allocation-id eipalloc-04e8a1d3 \\\n  --region us-east-1",
      },
    ],
    consoleUrl:
      "https://us-east-1.console.aws.amazon.com/vpcconsole/home?region=us-east-1#Addresses:",
    docUrl: "https://docs.aws.amazon.com/vpc/latest/userguide/vpc-eips.html",
  }),
  finding(8, {
    checkId: "security.open_ssh",
    title: "Port 22 open to the internet",
    category: "security",
    severity: "medium",
    region: "us-east-1",
    resource: globalRef("vpc", "Security group", "sg-0a41c7e2 · 0.0.0.0/0"),
    estimatedMonthlyCents: 0,
    firstSeenAt: iso(9 * DAY),
    whatItIs: "A security group rule allows SSH (port 22) from any IP address.",
    whyItCosts:
      "Bots scan the internet for open SSH within minutes. A weak key or password lets them in to mine crypto on your bill.",
    evidence: [
      { label: "Group", value: "sg-0a41c7e2" },
      { label: "Rule", value: "tcp/22 from 0.0.0.0/0" },
    ],
    fixSteps: [
      {
        order: 1,
        kind: "console",
        title: "Limit the rule to your IP",
        body: "Edit inbound rules and set the source to My IP, or remove the rule and use Session Manager.",
        consolePath: "EC2 › Security groups › sg-0a41c7e2 › Inbound rules",
      },
    ],
    consoleUrl:
      "https://us-east-1.console.aws.amazon.com/ec2/home?region=us-east-1#SecurityGroup:groupId=sg-0a41c7e2",
    docUrl: "https://docs.aws.amazon.com/vpc/latest/userguide/security-group-rules.html",
  }),
  finding(9, {
    checkId: "billing.budget_missing",
    title: "No budget or billing alarm",
    category: "billing",
    severity: "medium",
    region: null,
    resource: globalRef("billing", "Budgets", "billing"),
    estimatedMonthlyCents: 0,
    firstSeenAt: iso(40 * DAY),
    whatItIs: "The account has no AWS Budget and no billing alarm in us-east-1.",
    whyItCosts:
      "Nothing tells you when spending starts. A budget emails you before the credits run out.",
    evidence: [{ label: "Budgets", value: "0" }],
    fixSteps: [
      {
        order: 1,
        kind: "console",
        title: "Create a zero-spend or monthly budget",
        body: 'Use the template "Monthly cost budget" and add your email.',
        consolePath: "Billing and Cost Management › Budgets › Create budget",
      },
    ],
    consoleUrl: "https://console.aws.amazon.com/costmanagement/home#/budgets",
    docUrl: "https://docs.aws.amazon.com/cost-management/latest/userguide/budgets-create.html",
  }),
  finding(10, {
    checkId: "burner.log_retention",
    title: "3 log groups never expire",
    category: "burner",
    severity: "low",
    region: "ap-south-1",
    resource: ref(9),
    estimatedMonthlyCents: 48,
    firstSeenAt: iso(61 * DAY),
    whatItIs: "CloudWatch log groups with retention set to Never expire.",
    whyItCosts: `${HOUR_PRICE_NOTE.logs}. Small now, but it grows every day.`,
    evidence: [{ label: "Stored", value: "1.2 GB" }],
    fixSteps: [
      {
        order: 1,
        kind: "console",
        title: "Set a retention period",
        body: "Choose Actions, then Edit retention setting, and pick 14 days.",
        consolePath: "CloudWatch › Log groups",
      },
      {
        order: 2,
        kind: "cli",
        title: "AWS CLI",
        body: "Repeat for each log group.",
        command:
          "aws logs put-retention-policy \\\n  --log-group-name /aws/lambda/resize-image \\\n  --retention-in-days 14 \\\n  --region ap-south-1",
      },
    ],
    consoleUrl:
      "https://ap-south-1.console.aws.amazon.com/cloudwatch/home?region=ap-south-1#logsV2:log-groups",
    docUrl:
      "https://docs.aws.amazon.com/AmazonCloudWatch/latest/logs/Working-with-log-groups-and-streams.html",
  }),
  // Snoozed ("Mark as expected")
  finding(11, {
    checkId: "security.iam_user_no_mfa",
    title: "IAM user without MFA",
    category: "security",
    severity: "low",
    region: null,
    resource: globalRef("iam", "IAM user", "iam:user/ci-runner"),
    estimatedMonthlyCents: 0,
    firstSeenAt: iso(30 * DAY),
    status: "snoozed",
    snooze: { reason: "Service account with no console password", createdAt: iso(20 * DAY) },
    whatItIs: "An IAM user with a console password and no MFA device.",
    whyItCosts: "A guessed password gives access to whatever the user can do.",
    evidence: [{ label: "User", value: "ci-runner" }],
    fixSteps: [
      {
        order: 1,
        kind: "console",
        title: "Add MFA or remove the console password",
        body: "Service accounts should not have a console password.",
        consolePath: "IAM › Users › ci-runner › Security credentials",
      },
    ],
  }),
  // Fixed (verified by re-check) this month: $51 saved
  ...(
    [
      [
        12,
        "burner.load_balancer",
        "Load balancer left running",
        "elb",
        "Application Load Balancer",
        "app/k8s-web-7f2a",
        "eu-west-1",
        1643,
        6,
      ],
      [
        13,
        "burner.sagemaker_notebook",
        "SageMaker notebook running",
        "sagemaker",
        "ml.t3.medium notebook",
        "ml-course-notebook",
        "eu-west-1",
        2981,
        4,
      ],
      [
        14,
        "burner.old_snapshots",
        "Old EBS snapshots",
        "ebs",
        "4 snapshots · 95 GB",
        "snap-0c1d…",
        "ap-south-1",
        476,
        2,
      ],
    ] as const
  ).map(([n, checkId, title, service, type, awsId, region, cents, fixedDaysAgo]) =>
    finding(n, {
      checkId,
      title,
      category: "burner",
      severity: "medium",
      region,
      resource: {
        resourceId: null,
        service,
        resourceType: type,
        awsResourceId: awsId,
        name: null,
        region,
      },
      estimatedMonthlyCents: cents,
      firstSeenAt: iso((fixedDaysAgo + 5) * DAY),
      status: "fixed",
      fixedAt: iso(fixedDaysAgo * DAY),
      whatItIs: `${type} in ${region}.`,
      whyItCosts: "It was billed by the hour until you deleted it.",
      evidence: [],
      fixSteps: [],
    }),
  ),
];

export const RESOURCES: Resource[] = RAW_RESOURCES.map((r) => ({
  ...r,
  linkId: LINK_ID,
  openFindingIds: FINDINGS.filter(
    (f) => f.status === "open" && f.resource?.resourceId === r.id,
  ).map((f) => f.id),
}));

export const PROJECTS: Schemas["Project"][] = [
  {
    id: PROJECT_EKS,
    linkId: LINK_ID,
    name: "EKS workshop lab",
    explanation:
      "Created together by eksctl on the same day: a cluster, its NAT gateway, a node and an IP.",
    basis: "cloudformation_stack",
    createdAt: iso(9 * DAY),
    resourceCount: 4,
    estimatedMonthlyCents: 13991,
    resourceIds: [rid(1), rid(2), rid(3), rid(4)],
  },
  {
    id: PROJECT_RESUME,
    linkId: LINK_ID,
    name: "Resume website",
    explanation:
      "A static site: S3 bucket behind CloudFront with an ACM certificate. Free at this traffic.",
    basis: "tags",
    createdAt: iso(40 * DAY),
    resourceCount: 3,
    estimatedMonthlyCents: 0,
    resourceIds: [rid(5), rid(6), rid(7)],
  },
];

export const SCAN_REGIONS = [
  "us-east-1",
  "us-east-2",
  "us-west-1",
  "us-west-2",
  "ap-south-1",
  "ap-northeast-1",
  "ap-northeast-2",
  "ap-northeast-3",
  "ap-southeast-1",
  "ap-southeast-2",
  "ca-central-1",
  "eu-central-1",
  "eu-west-1",
  "eu-west-2",
  "eu-west-3",
  "eu-north-1",
  "sa-east-1",
];

export const SCANNED_AT = iso(4 * MIN);

// ------------------------------------------------------------------ runway + history

const CREDITS_TOTAL = 20000;
const CREDITS_LEFT = 14218;
/** Burn is $148.37 to $152.87 a month (the NAT gateway's data is unknown). */
const BURN = { minCents: 14837, maxCents: 14837 + NAT_RANGE.maxCents - NAT_RANGE.minCents };
/** Daily burn at each end: × 24 / 730, the scanner's month. */
const DAILY_BURN_RANGE = {
  minCents: Math.round((BURN.minCents * 24) / 730),
  maxCents: Math.round((BURN.maxCents * 24) / 730),
};
/** The runway projects from the high end (DECISIONS, prompt 10a). */
const DAILY_BURN = DAILY_BURN_RANGE.maxCents; // 503
const DAYS_LEFT = Math.floor(CREDITS_LEFT / DAILY_BURN); // 28

export const runway: Schemas["Runway"] = {
  linkId: LINK_ID,
  asOf: SCANNED_AT,
  accountPlan: "free",
  creditsRemainingCents: CREDITS_LEFT,
  creditsTotalCents: CREDITS_TOTAL,
  dailyBurnCents: DAILY_BURN,
  dailyBurnRange: DAILY_BURN_RANGE,
  burnBasis: "rangeHigh",
  planExpiresOn: isoDate(170 * DAY),
  projectedRunOutOn: isoDate(DAYS_LEFT * DAY),
  daysLeft: DAYS_LEFT,
  status: DAYS_LEFT <= 7 ? "critical" : DAYS_LEFT <= 14 ? "warning" : "ok",
};

/** 30 days of history plus the runway projection until credits run out. */
export function buildHistory(range: "30d" | "90d" | "12m"): Schemas["History"] {
  const days = range === "30d" ? 30 : range === "90d" ? 90 : 365;
  const points: Schemas["HistoryPoint"][] = [];
  for (let d = days - 1; d >= 0; d--) {
    // Burn jumped when the EKS workshop started 9 days ago, and again yesterday.
    const burn = d > 9 ? 2400 : d > 1 ? 11552 : d === 1 ? 11537 : 14837;
    const score = d > 9 ? 78 : d > 5 ? 55 : 41;
    const spentSince = Math.max(0, Math.min(d, 9)) * 380 + Math.max(0, d - 9) * 90;
    points.push({
      date: isoDate(-d * DAY),
      score,
      burnMonthlyCents: burn,
      // The NAT gateway (from the workshop 9 days ago) makes the burn a range.
      ...(d <= 9
        ? {
            burnMonthlyRange: {
              minCents: burn,
              maxCents: burn + NAT_RANGE.maxCents - NAT_RANGE.minCents,
            },
          }
        : {}),
      creditsRemainingCents: CREDITS_LEFT + spentSince,
      projected: false,
    });
  }
  for (let d = 1; d <= DAYS_LEFT + 1; d++) {
    points.push({
      date: isoDate(d * DAY),
      score: null,
      burnMonthlyCents: BURN.minCents,
      burnMonthlyRange: BURN,
      creditsRemainingCents: Math.max(0, CREDITS_LEFT - d * DAILY_BURN),
      projected: true,
    });
  }
  const fixed = FINDINGS.filter((f) => f.status === "fixed" && f.fixedAt).map((f) => ({
    findingId: f.id,
    title: f.title,
    severity: f.severity,
    fixedAt: f.fixedAt!,
    savedMonthlyCents: f.estimatedMonthlyCents,
  }));
  return {
    linkId: LINK_ID,
    range,
    points,
    fixed,
    savedTotalCents: fixed.reduce((t, x) => t + x.savedMonthlyCents, 0),
  };
}
