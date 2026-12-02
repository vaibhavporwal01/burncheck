import { delay, http, HttpResponse } from "msw";
import type { Schemas } from "@/lib/api/client";
import { costRange, sumRanges } from "@/lib/cost";
import { rangeField, totalOf } from "./ranges";
import { answerFor, MOCK_CHAT_DELAY_MS } from "@/lib/chat/mock";
import {
  buildReport,
  bySeverityThenCost,
  byCostThenSeverity,
  db,
  fxRate,
  LINK_ID,
  me,
  PROJECTS,
  recheck,
  runway,
  summary,
} from "./db";
import { buildHistory, SCAN_REGIONS } from "./fixtures";
import { connectHandlers } from "./handlers-connect";
import { extraHandlers } from "./handlers-extra";

/**
 * MSW handlers for api/openapi.yaml, used in the browser (dev, previews, e2e) and in
 * Vitest. The base is matched with a wildcard so both `/v1/...` and
 * `http://localhost:3000/v1/...` resolve.
 */
const API = "*/v1";
/** SPEC "Guardrails": 20 chat messages per user per day (the mock starts at 2 used). */
const CHAT_LIMIT = 20;

function problem(status: number, title: string, code?: string, detail?: string) {
  return HttpResponse.json(
    {
      type: "about:blank",
      title,
      status,
      ...(code ? { code } : {}),
      ...(detail ? { detail } : {}),
    },
    { status, headers: { "Content-Type": "application/problem+json" } },
  );
}
const notFound = () => problem(404, "Not found", "not_found");

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** Every resource is scoped to the caller's link: unknown or foreign link -> 404. */
function checkLink(url: URL) {
  const linkId = url.searchParams.get("linkId");
  return linkId === LINK_ID;
}

function requireIdempotencyKey(request: Request) {
  const key = request.headers.get("Idempotency-Key");
  return key !== null && UUID.test(key);
}

function paginate<T>(items: T[], url: URL) {
  const limit = Math.min(100, Math.max(1, Number(url.searchParams.get("limit") ?? 25) || 25));
  const cursor = url.searchParams.get("cursor");
  const offset = cursor ? Number(atob(cursor)) || 0 : 0;
  const page = items.slice(offset, offset + limit);
  const next = offset + limit < items.length ? btoa(String(offset + limit)) : null;
  return { items: page, nextCursor: next };
}

/** Rejects unknown fields like the real API (CLAUDE.md rule 6). */
async function readJson<T extends object>(
  request: Request,
  allowed: (keyof T)[],
): Promise<T | null> {
  try {
    const body = (await request.json()) as T;
    if (typeof body !== "object" || body === null) return null;
    if (Object.keys(body).some((k) => !allowed.includes(k as keyof T))) return null;
    return body;
  } catch {
    return null;
  }
}

const list = (url: URL, name: string) =>
  url.searchParams
    .getAll(name)
    .flatMap((v) => v.split(","))
    .filter(Boolean);

export const handlers = [
  // Like the real API: every call needs a Firebase ID token, except the auto-connect
  // callback (called from the student's AWS account). App Check is sent but not enforced.
  http.all(`${API}/*`, ({ request }) => {
    const path = new URL(request.url).pathname;
    if (path.endsWith("/links/callback")) return undefined;
    if (!request.headers.get("Authorization")?.startsWith("Bearer ")) {
      return problem(401, "Sign in again", "unauthenticated");
    }
    return undefined;
  }),
  ...connectHandlers,
  ...extraHandlers,
  http.get(`${API}/me`, () =>
    HttpResponse.json({
      ...me,
      links: db.links.map(({ id, label, accountId, accountAlias, status }) => ({
        id,
        label,
        accountId,
        accountAlias,
        status,
      })),
    }),
  ),

  http.delete(`${API}/me`, () => {
    db.deleted = true;
    return new HttpResponse(null, { status: 204 });
  }),

  http.delete(`${API}/links/:linkId`, ({ params }) => {
    const before = db.links.length;
    db.links = db.links.filter((l) => l.id !== params.linkId || l.id === LINK_ID);
    // The mock keeps the primary demo account so the app stays usable.
    if (params.linkId === LINK_ID)
      return problem(409, "Disconnect the demo account from a real backend", "conflict");
    return db.links.length < before ? new HttpResponse(null, { status: 204 }) : notFound();
  }),

  http.get(`${API}/fx/usd-inr`, () => HttpResponse.json(fxRate)),

  http.get(`${API}/links`, () => HttpResponse.json({ items: db.links })),

  http.get(`${API}/reports/latest`, ({ request }) => {
    const url = new URL(request.url);
    if (!checkLink(url)) return notFound();
    return HttpResponse.json(buildReport());
  }),

  http.get(`${API}/credits/runway`, ({ request }) => {
    if (!checkLink(new URL(request.url))) return notFound();
    return HttpResponse.json(runway);
  }),

  http.get(`${API}/history`, ({ request }) => {
    const url = new URL(request.url);
    if (!checkLink(url)) return notFound();
    const range = (url.searchParams.get("range") ?? "30d") as "30d" | "90d" | "12m";
    if (!["30d", "90d", "12m"].includes(range))
      return problem(400, "Invalid range", "validation_failed");
    const h = buildHistory(range);
    // Include fixes made during this session.
    const known = new Set(h.fixed.map((f) => f.findingId));
    for (const f of db.findings) {
      if (f.status === "fixed" && f.fixedAt && !known.has(f.id)) {
        h.fixed.unshift({
          findingId: f.id,
          title: f.title,
          severity: f.severity,
          fixedAt: f.fixedAt,
          savedMonthlyCents: f.estimatedMonthlyCents,
          ...rangeField("savedMonthlyRange", costRange(f)),
        });
        h.savedTotalCents += f.estimatedMonthlyCents;
        const saved = sumRanges([
          h.savedTotalRange ?? {
            minCents: h.savedTotalCents - f.estimatedMonthlyCents,
            maxCents: h.savedTotalCents - f.estimatedMonthlyCents,
          },
          costRange(f),
        ]);
        Object.assign(h, rangeField("savedTotalRange", saved));
      }
    }
    return HttpResponse.json(h);
  }),

  // ------------------------------------------------------------ findings
  http.get(`${API}/findings`, ({ request }) => {
    const url = new URL(request.url);
    if (!checkLink(url)) return notFound();
    const severity = list(url, "severity");
    const status = list(url, "status");
    const category = url.searchParams.get("category");
    const sort = url.searchParams.get("sort") ?? "cost";
    let items = db.findings.filter(
      (f) =>
        (severity.length === 0 || severity.includes(f.severity)) &&
        (status.length === 0 || status.includes(f.status)) &&
        (!category || f.category === category),
    );
    items = [...items].sort(
      sort === "severity"
        ? bySeverityThenCost
        : sort === "newest"
          ? (a, b) => b.firstSeenAt.localeCompare(a.firstSeenAt)
          : byCostThenSeverity,
    );
    return HttpResponse.json(paginate(items.map(summary), url));
  }),

  http.get(`${API}/findings/:findingId`, ({ params }) => {
    const f = db.findings.find((x) => x.id === params.findingId);
    return f ? HttpResponse.json(f) : notFound();
  }),

  http.post(`${API}/findings/:findingId/recheck`, async ({ params, request }) => {
    if (!requireIdempotencyKey(request))
      return problem(400, "Idempotency-Key header is required", "validation_failed");
    const f = db.findings.find((x) => x.id === params.findingId);
    if (!f) return notFound();
    await delay(900);
    return HttpResponse.json(recheck(f));
  }),

  http.post(`${API}/findings/:findingId/snooze`, async ({ params, request }) => {
    const f = db.findings.find((x) => x.id === params.findingId);
    if (!f) return notFound();
    const body = await readJson<Schemas["SnoozeRequest"]>(request, ["reason"]);
    const reason = body?.reason?.trim();
    if (!reason || reason.length > 200)
      return problem(400, "A reason of 1 to 200 characters is required", "validation_failed");
    if (f.status === "fixed") return problem(409, "Fixed findings cannot be snoozed", "conflict");
    f.status = "snoozed";
    f.snooze = { reason, createdAt: new Date().toISOString() };
    return HttpResponse.json(f);
  }),

  http.post(`${API}/findings/:findingId/wrong-reports`, async ({ params, request }) => {
    const f = db.findings.find((x) => x.id === params.findingId);
    if (!f) return notFound();
    const body = await readJson<Schemas["WrongFindingReportRequest"]>(request, [
      "note",
      "includeResourceName",
    ]);
    if (!body || (body.note !== undefined && body.note.length > 1000))
      return problem(400, "Invalid report", "validation_failed");
    const report: Schemas["WrongFindingReport"] = {
      id: crypto.randomUUID(),
      checkId: f.checkId,
      region: f.region,
      note: body.note?.trim() || null,
      resourceName: body.includeResourceName
        ? (f.resource?.name ?? f.resource?.awsResourceId ?? null)
        : null,
      status: "open",
      createdAt: new Date().toISOString(),
    };
    db.wrongReports.push(report);
    return HttpResponse.json(report, { status: 201 });
  }),

  // ------------------------------------------------------------ inventory
  http.get(`${API}/inventory`, ({ request }) => {
    const url = new URL(request.url);
    if (!checkLink(url)) return notFound();
    const services = list(url, "service");
    const regions = list(url, "region");
    const projectId = url.searchParams.get("projectId");
    const q = url.searchParams.get("q")?.toLowerCase().trim();
    const sort = url.searchParams.get("sort") ?? "cost_desc";
    let items = db.resources.filter(
      (r) =>
        (services.length === 0 || services.includes(r.service)) &&
        (regions.length === 0 || (r.region !== null && regions.includes(r.region))) &&
        (!projectId || r.projectId === projectId) &&
        (!q || [r.name, r.awsResourceId, r.resourceType].some((v) => v?.toLowerCase().includes(q))),
    );
    const cmp: Record<string, (a: Schemas["Resource"], b: Schemas["Resource"]) => number> = {
      cost_desc: (a, b) =>
        b.estimatedMonthlyCents - a.estimatedMonthlyCents ||
        a.awsResourceId.localeCompare(b.awsResourceId),
      cost_asc: (a, b) =>
        a.estimatedMonthlyCents - b.estimatedMonthlyCents ||
        a.awsResourceId.localeCompare(b.awsResourceId),
      name: (a, b) => (a.name ?? a.awsResourceId).localeCompare(b.name ?? b.awsResourceId),
      region: (a, b) => (a.region ?? "").localeCompare(b.region ?? ""),
      service: (a, b) => a.service.localeCompare(b.service),
      newest: (a, b) => (b.createdAt ?? "").localeCompare(a.createdAt ?? ""),
    };
    items = [...items].sort(cmp[sort] ?? cmp.cost_desc);
    return HttpResponse.json({
      ...paginate(items, url),
      totalCount: items.length,
      totalMonthlyCents: totalOf(items).minCents,
      ...rangeField("totalMonthlyRange", totalOf(items)),
    });
  }),

  http.get(`${API}/inventory/projects`, ({ request }) => {
    if (!checkLink(new URL(request.url))) return notFound();
    const live = new Set(db.resources.map((r) => r.id));
    const items = PROJECTS.map((p) => {
      const ids = p.resourceIds.filter((i) => live.has(i));
      const total = totalOf(db.resources.filter((r) => ids.includes(r.id)));
      return {
        ...p,
        resourceIds: ids,
        resourceCount: ids.length,
        estimatedMonthlyCents: total.minCents,
        ...rangeField("estimatedMonthlyRange", total),
      };
    });
    const ungrouped = db.resources.filter((r) => !r.projectId);
    return HttpResponse.json({
      items,
      ungroupedResourceCount: ungrouped.length,
      ungroupedMonthlyCents: totalOf(ungrouped).minCents,
      ...rangeField("ungroupedMonthlyRange", totalOf(ungrouped)),
    });
  }),

  // ------------------------------------------------------------ scans
  http.post(`${API}/scans`, async ({ request }) => {
    if (!requireIdempotencyKey(request))
      return problem(400, "Idempotency-Key header is required", "validation_failed");
    const body = await readJson<Schemas["TriggerScanRequest"]>(request, ["linkId"]);
    const link = body && db.links.find((l) => l.id === body.linkId && l.status === "connected");
    if (!body || !link) return notFound();
    // Dedupe per link within 5 minutes (CLAUDE.md rule 8).
    const recent = db.scans.find(
      (s) => s.linkId === link.id && Date.now() - new Date(s.queuedAt).getTime() < 5 * 60_000,
    );
    if (recent) return HttpResponse.json(recent, { status: 202 });
    const scan: Schemas["Scan"] = {
      id: crypto.randomUUID(),
      linkId: link.id,
      status: "queued",
      trigger: "manual",
      queuedAt: new Date().toISOString(),
      startedAt: null,
      finishedAt: null,
      regions: SCAN_REGIONS.map((region) => ({ region, status: "pending", findingsCount: 0 })),
      reportId: null,
    };
    db.scans.push(scan);
    return HttpResponse.json(scan, { status: 202 });
  }),

  http.get(`${API}/scans/:scanId`, ({ params }) => {
    const scan = db.scans.find((x) => x.id === params.scanId);
    return scan ? HttpResponse.json(scan) : notFound();
  }),

  // ------------------------------------------------------------ AI
  http.post(`${API}/ai/chat`, async ({ request }) => {
    const body = await readJson<Schemas["ChatRequest"]>(request, [
      "linkId",
      "conversationId",
      "message",
      "context",
      "currency",
    ]);
    if (
      !body ||
      typeof body.message !== "string" ||
      !body.message.trim() ||
      body.message.length > 2000
    ) {
      return problem(400, "Invalid message", "validation_failed");
    }
    if (body.linkId !== LINK_ID) return notFound();
    // Ownership check on context ids (CLAUDE.md rule 3).
    if (body.context?.findingId && !db.findings.some((f) => f.id === body.context?.findingId))
      return notFound();
    if (body.context?.resourceId && !db.resources.some((r) => r.id === body.context?.resourceId))
      return notFound();

    await delay(MOCK_CHAT_DELAY_MS);
    const conversationId = body.conversationId ?? crypto.randomUUID();
    const now = new Date().toISOString();
    const userMessage: Schemas["ChatMessage"] = {
      id: crypto.randomUUID(),
      role: "user",
      content: body.message,
      createdAt: now,
      citations: [],
      actions: [],
      generalKnowledge: false,
    };
    const reply: Schemas["ChatMessage"] = {
      id: crypto.randomUUID(),
      role: "assistant",
      createdAt: now,
      ...answerFor(body),
    };
    const history = db.conversations.get(conversationId) ?? [];
    db.conversations.set(conversationId, [...history, userMessage, reply]);
    db.chatCount += 1;
    if (db.chatCount > CHAT_LIMIT) {
      return problem(429, "Daily limit reached, resets at midnight", "ai_daily_limit");
    }
    return HttpResponse.json({
      conversationId,
      userMessage,
      reply,
      quota: { remaining: CHAT_LIMIT - db.chatCount, limit: CHAT_LIMIT },
    } satisfies Schemas["ChatResponse"]);
  }),

  http.get(`${API}/ai/conversations/:conversationId`, ({ params }) => {
    const messages = db.conversations.get(String(params.conversationId));
    if (!messages) return notFound();
    return HttpResponse.json({
      id: String(params.conversationId),
      linkId: LINK_ID,
      messages,
      expiresAt: new Date(Date.now() + 7 * 86_400_000).toISOString(),
    } satisfies Schemas["Conversation"]);
  }),
];
