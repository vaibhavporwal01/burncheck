/** The 17 default-enabled commercial regions BurnCheck scans. */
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

export function regionName(code: string | null | undefined): string {
  if (!code) return "Global";
  return REGIONS.find((r) => r.code === code)?.name ?? code;
}
