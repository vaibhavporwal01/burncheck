import type { Schemas } from "@/lib/api/client";

/**
 * Static mock data for the app shell. Prompt 4 replaces this with MSW fixtures served
 * through TanStack Query; keep the shapes identical to the OpenAPI schemas.
 */

export const MOCK_LINK_ID = "4f8a2c1e-7b3d-4e9a-9c2f-1a6b8d0e3f57";

export const mockMe: Schemas["Me"] = {
  uid: "mock-uid-0001",
  email: "student@example.com",
  displayName: "Vaibhav Porwal",
  photoUrl: null,
  isAdmin: true,
  createdAt: "2026-11-01T09:00:00Z",
  activeLinkId: MOCK_LINK_ID,
  links: [
    {
      id: MOCK_LINK_ID,
      label: "personal",
      accountId: "482100007731",
      accountAlias: "vaibhav-personal",
      status: "connected",
    },
  ],
};

export const mockRunway: Schemas["Runway"] = {
  linkId: MOCK_LINK_ID,
  asOf: "2026-11-12T15:07:00Z",
  accountPlan: "free",
  creditsRemainingCents: 14218,
  creditsTotalCents: 20000,
  dailyBurnCents: 493,
  planExpiresOn: "2027-04-30",
  projectedRunOutOn: "2026-12-10",
  daysLeft: 28,
  status: "ok",
};

export const mockLastScan = {
  minutesAgo: 4,
  regionCount: 17,
};

/** The 17 default-enabled commercial regions. */
export const REGIONS: { code: string; name: string }[] = [
  { code: "us-east-1", name: "N. Virginia" },
  { code: "us-east-2", name: "Ohio" },
  { code: "us-west-1", name: "N. California" },
  { code: "us-west-2", name: "Oregon" },
  { code: "ap-south-1", name: "Mumbai" },
  { code: "ap-northeast-1", name: "Tokyo" },
  { code: "ap-northeast-2", name: "Seoul" },
  { code: "ap-northeast-3", name: "Osaka" },
  { code: "ap-southeast-1", name: "Singapore" },
  { code: "ap-southeast-2", name: "Sydney" },
  { code: "ca-central-1", name: "Canada" },
  { code: "eu-central-1", name: "Frankfurt" },
  { code: "eu-west-1", name: "Ireland" },
  { code: "eu-west-2", name: "London" },
  { code: "eu-west-3", name: "Paris" },
  { code: "eu-north-1", name: "Stockholm" },
  { code: "sa-east-1", name: "São Paulo" },
];

/** "482100007731" -> "4821 •••• 7731". Never show a full account id in chrome. */
export function maskAccountId(accountId: string | null): string {
  if (!accountId) return "not connected";
  return `${accountId.slice(0, 4)} •••• ${accountId.slice(-4)}`;
}
