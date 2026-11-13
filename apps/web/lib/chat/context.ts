import type { Schemas } from "@/lib/api/client";

export type ChatPage = Schemas["ChatPage"];
export type ChatContext = Schemas["ChatContext"];

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** Derive the Quick Ask context `{ page, findingId?, resourceId? }` from the route. */
export function contextFromPath(pathname: string): ChatContext {
  const finding = pathname.match(/^\/app\/findings\/([^/]+)/);
  if (finding?.[1] && UUID.test(finding[1])) return { page: "finding", findingId: finding[1] };

  const map: [RegExp, ChatPage][] = [
    [/^\/app\/inventory/, "inventory"],
    [/^\/app\/plan/, "plan"],
    [/^\/app\/teardown/, "teardown"],
    [/^\/app\/act-now/, "act_now"],
    [/^\/app\/history/, "history"],
    [/^\/app\/settings/, "settings"],
    [/^\/app\/ask/, "ask"],
    [/^\/admin/, "admin"],
  ];
  for (const [re, page] of map) if (re.test(pathname)) return { page };
  return { page: "home" };
}

export const PAGE_LABEL: Record<ChatPage, string> = {
  home: "Home",
  finding: "Finding",
  inventory: "Inventory",
  plan: "Plan",
  teardown: "Teardown",
  act_now: "Act now",
  history: "History",
  settings: "Settings",
  ask: "Ask",
  admin: "Admin",
};

/** Page-aware suggested questions (DESIGN.md 6: 3 or 4 per page). */
export const SUGGESTIONS: Record<ChatPage, string[]> = {
  home: ["What should I fix first?", "Why is my score low?", "What is safe to delete?"],
  finding: [
    "Explain this finding simply",
    "Is it safe to delete this?",
    "How much will fixing this save?",
  ],
  inventory: [
    "What is the most expensive resource?",
    "Which resources look forgotten?",
    "What runs in regions I never use?",
  ],
  plan: [
    "What will this tutorial cost per day?",
    "Which step is the most expensive?",
    "What should I delete afterwards?",
  ],
  teardown: ["What is still running?", "How do I delete a NAT gateway?", "Am I all clean?"],
  act_now: [
    "What do I do first?",
    "How do I check CloudTrail for misuse?",
    "Should I contact AWS Support?",
  ],
  history: [
    "Why did my credits drop this week?",
    "How much have I saved?",
    "When will my credits run out?",
  ],
  settings: [
    "What do alert thresholds do?",
    "How do I disconnect an account?",
    "What can BurnCheck see?",
  ],
  ask: [
    "What should I fix first?",
    "Why did my credits drop this week?",
    "What is safe to delete?",
  ],
  admin: ["Which checks fail most often?", "How close are we to the AI cap?"],
};
