import type { Schemas } from "@/lib/api/client";

type ChatRequest = Schemas["ChatRequest"];
type ChatResponse = Schemas["ChatResponse"];

/** DESIGN.md 6: the mock returns the full answer after an 800 ms delay (no streaming). */
export const MOCK_CHAT_DELAY_MS = 800;

const FINDING_KEY = "0b6e1d3a-2f4c-4a8e-9d17-5c3b2a1f0e01";
const FINDING_EKS = "0b6e1d3a-2f4c-4a8e-9d17-5c3b2a1f0e02";

function answerFor(
  req: ChatRequest,
): Pick<Schemas["ChatMessage"], "content" | "citations" | "generalKnowledge"> {
  const q = req.message.toLowerCase();
  if (q.includes("first") || q.includes("fix")) {
    return {
      content:
        "Start with the exposed access key. It is critical and costs nothing to fix. Then clear the EKS workshop leftovers, which burn $136 a month.",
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
  return {
    content:
      "Your account burns about $148 a month. Most of it is the EKS cluster and its NAT gateway in us-east-1. At this rate your credits last about 28 days.",
    citations: [],
    generalKnowledge: false,
  };
}

/** Stand-in for POST /v1/ai/chat until MSW is wired up (prompt 4). */
export async function mockChat(
  req: ChatRequest,
  now: () => Date = () => new Date(),
): Promise<ChatResponse> {
  await new Promise((r) => setTimeout(r, MOCK_CHAT_DELAY_MS));
  const conversationId = req.conversationId ?? crypto.randomUUID();
  const ts = now().toISOString();
  return {
    conversationId,
    userMessage: {
      id: crypto.randomUUID(),
      role: "user",
      content: req.message,
      createdAt: ts,
      citations: [],
      actions: [],
      generalKnowledge: false,
    },
    reply: {
      id: crypto.randomUUID(),
      role: "assistant",
      createdAt: ts,
      actions: [],
      ...answerFor(req),
    },
  };
}
