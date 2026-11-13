import type { Schemas } from "@/lib/api/client";

/** DESIGN.md 6: the mock returns the full answer after an 800 ms delay (no streaming). */
export const MOCK_CHAT_DELAY_MS = 800;

// Finding ids from lib/mocks/fixtures.ts (exposed key, EKS cluster).
const FINDING_KEY = "0b6e1d3a-0000-4000-8000-000000000001";
const FINDING_EKS = "0b6e1d3a-0000-4000-8000-000000000002";

/** Canned answers used by the MSW chat handler until services/ai exists. */
export function answerFor(
  req: Pick<Schemas["ChatRequest"], "message">,
): Pick<Schemas["ChatMessage"], "content" | "citations" | "generalKnowledge"> {
  const q = req.message.toLowerCase();
  if (q.includes("first") || q.includes("fix")) {
    return {
      content:
        "Start with the exposed access key. It is critical and costs nothing to fix. Then clear the EKS workshop leftovers, which burn $140 a month.",
      citations: [
        { kind: "finding", id: FINDING_KEY, label: "Access key exposed" },
        { kind: "finding", id: FINDING_EKS, label: "EKS workshop lab" },
      ],
      generalKnowledge: false,
    };
  }
  if (q.includes("delete")) {
    return {
      content:
        "The unattached EBS volume and the idle Elastic IP are not used by anything running. Snapshot the volume first if you might need its data.",
      citations: [],
      generalKnowledge: false,
    };
  }
  if (q.includes("nat")) {
    return {
      content:
        "A NAT gateway lets private subnets reach the internet. It is billed per hour plus per GB processed, even when idle.",
      citations: [],
      generalKnowledge: true,
    };
  }
  return {
    content:
      "Your account burns about $148 a month. Most of it is the EKS cluster and its NAT gateway in us-east-1. At this rate your credits last about 28 days.",
    citations: [],
    generalKnowledge: false,
  };
}
