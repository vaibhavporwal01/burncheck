import type { Metadata } from "next";
import { FirstScanScreen } from "@/components/first-scan/first-scan-screen";
import { z } from "@/lib/zod";

export const metadata: Metadata = { title: "First scan" };

const idSchema = z.uuid();

export default async function FirstScanPage({ searchParams }: PageProps<"/connect/scan">) {
  const { id } = await searchParams;
  const parsed = idSchema.safeParse(id);
  return <FirstScanScreen scanId={parsed.success ? parsed.data : null} />;
}
