import type { Schemas } from "@/lib/api/client";

/** DESIGN.md 6: the mock returns the full answer after an 800 ms delay (no streaming). */
export const MOCK_CHAT_DELAY_MS = 800;

// Ids from lib/mocks/fixtures.ts.
const F = (n: number) => `0b6e1d3a-0000-4000-8000-${String(n).padStart(12, "0")}`;
const R = (n: number) => `1c7f2e4b-0000-4000-8000-${String(n).padStart(12, "0")}`;

type Answer = Pick<
  Schemas["ChatMessage"],
  "content" | "citations" | "generalKnowledge" | "actions" | "trace"
>;

const trace = (
  tools: [string, number][],
  numberCheck: "passed" | "skipped" = "passed",
): Schemas["ChatTrace"] => ({
  provider: "groq",
  model: "gpt-oss-120b",
  fallbackUsed: false,
  numberCheck,
  toolCalls: tools.map(([name, durationMs]) => ({ name, durationMs })),
});

/** Canned answers used by the MSW chat handler until services/ai exists. */
export function answerFor(req: Pick<Schemas["ChatRequest"], "message">): Answer {
  const q = req.message.toLowerCase();
  if (q.includes("credit") || q.includes("drop") || q.includes("still running")) {
    return {
      content:
        "Three resources from your EKS workshop are still running in us-east-1. Together they burn $136 a month, which is 92% of your total. At this rate your $142.18 of credits runs out in about 28 days.",
      citations: [
        { kind: "resource", id: R(1), label: "eks-workshop-demo · EKS control plane" },
        { kind: "resource", id: R(2), label: "nat-0f3a91c2d7 · NAT gateway" },
        { kind: "resource", id: R(3), label: "i-08c4e1b7a92f · EC2 t3.medium" },
      ],
      actions: [
        { kind: "start_teardown", label: "Start a teardown checklist for EKS workshop lab?" },
      ],
      generalKnowledge: false,
      trace: trace([
        ["get_findings()", 38],
        ["get_history(7d)", 41],
        ["get_runway()", 12],
        ["price_resource(nat)", 9],
      ]),
    };
  }
  if (q.includes("first") || q.includes("fix")) {
    return {
      content:
        "Start with the exposed access key. It is critical and costs nothing to fix. Then clear the EKS workshop leftovers, which burn $140 a month.",
      citations: [
        { kind: "finding", id: F(1), label: "Access key exposed" },
        { kind: "finding", id: F(2), label: "EKS workshop lab" },
      ],
      actions: [],
      generalKnowledge: false,
      trace: trace([
        ["get_findings()", 36],
        ["get_inventory(running)", 44],
      ]),
    };
  }
  if (q.includes("runway") && q.includes("alert")) {
    return {
      content:
        "I can alert you when your credits runway drops under 10 days. Confirm below to turn it on.",
      citations: [],
      actions: [
        {
          kind: "set_runway_alert",
          label: "Alert me when runway is under 10 days",
          runwayDays: 10,
        },
      ],
      generalKnowledge: false,
      trace: trace([["get_runway()", 11]], "skipped"),
    };
  }
  if (q.includes("delete") || q.includes("nat")) {
    return {
      content:
        "Yes, once the EKS node group is gone. Nothing else in vpc-09b1e2a4 routes through it. Delete the cluster first, then the gateway, then release its Elastic IP.",
      citations: [{ kind: "finding", id: F(3), label: "NAT gateway running" }],
      actions: [],
      generalKnowledge: false,
      trace: trace(
        [
          ["get_inventory(vpc-09b1e2a4)", 52],
          ["get_findings()", 31],
        ],
        "skipped",
      ),
    };
  }
  return {
    content:
      "Your account burns about $148 a month. Most of it is the EKS cluster and its NAT gateway in us-east-1. At this rate your credits last about 28 days.",
    citations: [],
    actions: [],
    generalKnowledge: false,
    trace: trace([
      ["get_runway()", 12],
      ["get_inventory()", 47],
    ]),
  };
}
