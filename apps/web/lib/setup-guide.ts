import guide from "@/content/setup-guide.json";
import policy from "@/lib/generated/readonly-policy.json";
import { z } from "@/lib/zod";

const step = z.strictObject({
  title: z.string().min(1),
  body: z.string().min(1),
  path: z.string().includes(" › ").optional(),
  copy: z.enum(["trustPolicy", "permissionsPolicy"]).optional(),
});

const tab = z.strictObject({
  id: z.enum(["cloudformation", "manual"]),
  label: z.string().min(1),
  badge: z.string().optional(),
  steps: z.array(step).length(6),
  troubleshooting: z.array(z.strictObject({ error: z.string(), fix: z.string() })).min(3),
  removeAccess: z.strictObject({ body: z.string(), path: z.string().includes(" › ") }),
});

export const setupGuideSchema = z.strictObject({
  $comment: z.string(),
  title: z.string(),
  subtitle: z.string(),
  beforeYouStart: z.array(z.strictObject({ ok: z.boolean(), text: z.string() })).min(3),
  tabs: z.array(tab).length(2),
});

export type SetupGuide = z.infer<typeof setupGuideSchema>;
export type GuideTab = SetupGuide["tabs"][number];

/** Parsed at module load: a malformed content file fails the build and the tests. */
export const setupGuide: SetupGuide = setupGuideSchema.parse(guide);

export interface GuideVars {
  externalId: string;
  roleName: string;
}

/** Fill {placeholders}. The action count always comes from the generated template data. */
export function fill(text: string, vars: GuideVars): string {
  return text
    .replaceAll("{externalId}", vars.externalId)
    .replaceAll("{roleName}", vars.roleName)
    .replaceAll("{count}", String(policy.count));
}
