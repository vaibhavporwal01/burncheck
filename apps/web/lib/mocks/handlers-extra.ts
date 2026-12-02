import { delay, http, HttpResponse } from "msw";
import type { Schemas } from "@/lib/api/client";
import { costRange } from "@/lib/cost";
import { rangeField } from "./ranges";
import { db, LINK_ID } from "./db";
import { ADMIN_USERS, buildAdminOverview, buildPreview } from "./fixtures-extra";

/** Handlers for prompt 5 screens (plan, teardown, act now, settings, admin). */
const API = "*/v1";

function problem(status: number, title: string, code?: string) {
  return HttpResponse.json(
    { type: "about:blank", title, status, ...(code ? { code } : {}) },
    { status, headers: { "Content-Type": "application/problem+json" } },
  );
}
const notFound = () => problem(404, "Not found", "not_found");

async function readJson<T extends object>(request: Request, allowed: string[]): Promise<T | null> {
  try {
    const body = (await request.json()) as T;
    if (typeof body !== "object" || body === null || Array.isArray(body)) return null;
    if (Object.keys(body).some((k) => !allowed.includes(k))) return null;
    return body;
  } catch {
    return null;
  }
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const hasKey = (r: Request) => UUID.test(r.headers.get("Idempotency-Key") ?? "");
const TIME = /^([01]\d|2[0-3]):[0-5]\d$/;

/** Teardown: what from the plan (or the whole account) is still running. */
function buildTeardown(planId: string | null): Schemas["Teardown"] {
  const plan = planId ? db.plans.find((p) => p.id === planId) : undefined;
  const wanted = plan ? new Set(plan.preview.resources.map((r) => r.service)) : null;
  const running = db.resources.filter(
    (r) => r.estimatedMonthlyCents > 0 && (!wanted || wanted.has(r.service)),
  );
  const items: Schemas["TeardownItem"][] = running.map((r) => ({
    id: crypto.randomUUID(),
    label: `${r.resourceType.split(" · ")[0]} ${r.name ?? r.awsResourceId}`,
    service: r.service,
    region: r.region,
    resourceId: r.id,
    findingId: r.openFindingIds[0] ?? null,
    estimatedMonthlyCents: r.estimatedMonthlyCents,
    ...rangeField("estimatedMonthlyRange", costRange(r)),
    state: "still_running",
  }));
  // Items the user already removed (re-checked) show as gone.
  for (const f of db.findings.filter(
    (x) => x.status === "fixed" && x.category === "burner" && x.resource,
  )) {
    if (wanted && !wanted.has(f.resource!.service)) continue;
    items.push({
      id: crypto.randomUUID(),
      label: f.title,
      service: f.resource!.service,
      region: f.region,
      resourceId: null,
      findingId: f.id,
      estimatedMonthlyCents: 0,
      state: "gone",
    });
  }
  // Safe delete order: things that hold others open go first (SPEC "Teardown mode").
  const ORDER = ["elb", "ec2", "eks", "vpc", "eip", "ebs", "logs"];
  const rank = (svc: string) => (ORDER.indexOf(svc) === -1 ? ORDER.length : ORDER.indexOf(svc));
  items.sort((a, b) => rank(a.service) - rank(b.service));
  return {
    id: crypto.randomUUID(),
    linkId: LINK_ID,
    planId: plan?.id ?? null,
    status: "complete",
    createdAt: new Date().toISOString(),
    items,
    allClean: items.every((i) => i.state === "gone"),
  };
}

export const extraHandlers = [
  // -------------------------------------------------------------- plan (AI preview)
  http.post(`${API}/ai/preview`, async ({ request }) => {
    const body = await readJson<{ url?: string; text?: string }>(request, ["url", "text"]);
    const ok =
      body &&
      ((typeof body.url === "string" &&
        /^https:\/\//.test(body.url) &&
        body.url.length <= 2048 &&
        !body.text) ||
        (typeof body.text === "string" &&
          body.text.length >= 20 &&
          body.text.length <= 20000 &&
          !body.url));
    if (!ok)
      return problem(
        400,
        "Paste an https:// link or at least 20 characters of steps",
        "validation_failed",
      );
    await delay(1200);
    if ((body.url ?? body.text ?? "").includes("unparseable")) {
      return problem(
        422,
        "We couldn't read any AWS resources from this tutorial",
        "preview_unparseable",
      );
    }
    const preview = buildPreview(body.url ?? null);
    db.previews.set(preview.id, preview);
    return HttpResponse.json(preview);
  }),

  http.get(`${API}/plans`, () => HttpResponse.json({ items: db.plans, nextCursor: null })),

  http.post(`${API}/plans`, async ({ request }) => {
    const body = await readJson<Schemas["SavePlanRequest"]>(request, ["previewId", "name"]);
    const preview = body && db.previews.get(body.previewId);
    if (!preview) return notFound();
    const plan: Schemas["Plan"] = {
      id: crypto.randomUUID(),
      name: body.name?.trim() || preview.title,
      preview,
      createdAt: new Date().toISOString(),
      lastTeardownId: null,
    };
    db.plans.unshift(plan);
    return HttpResponse.json(plan, { status: 201 });
  }),

  http.get(`${API}/plans/:planId`, ({ params }) => {
    const plan = db.plans.find((p) => p.id === params.planId);
    return plan ? HttpResponse.json(plan) : notFound();
  }),

  // -------------------------------------------------------------- teardown
  http.post(`${API}/teardown`, async ({ request }) => {
    if (!hasKey(request))
      return problem(400, "Idempotency-Key header is required", "validation_failed");
    const body = await readJson<Schemas["StartTeardownRequest"]>(request, ["linkId", "planId"]);
    if (!body || body.linkId !== LINK_ID) return notFound();
    if (body.planId && !db.plans.some((p) => p.id === body.planId)) return notFound();
    await delay(700);
    const t = buildTeardown(body.planId ?? null);
    db.teardowns.set(t.id, t);
    const plan = db.plans.find((p) => p.id === body.planId);
    if (plan) plan.lastTeardownId = t.id;
    return HttpResponse.json(t, { status: 202 });
  }),

  http.get(`${API}/teardown/:teardownId`, ({ params }) => {
    const t = db.teardowns.get(String(params.teardownId));
    return t ? HttpResponse.json(t) : notFound();
  }),

  // -------------------------------------------------------------- act now
  http.get(`${API}/act-now`, ({ request }) => {
    if (new URL(request.url).searchParams.get("linkId") !== LINK_ID) return notFound();
    return HttpResponse.json({ items: db.incidents });
  }),

  http.get(`${API}/act-now/:incidentId`, ({ params }) => {
    const inc = db.incidents.find((i) => i.id === params.incidentId);
    return inc ? HttpResponse.json(inc) : notFound();
  }),

  http.patch(`${API}/act-now/:incidentId/steps/:stepId`, async ({ params, request }) => {
    const inc = db.incidents.find((i) => i.id === params.incidentId);
    const s = inc?.steps.find((x) => x.id === params.stepId);
    if (!inc || !s) return notFound();
    const body = await readJson<{ done: boolean }>(request, ["done"]);
    if (!body || typeof body.done !== "boolean")
      return problem(400, "done must be true or false", "validation_failed");
    s.done = body.done;
    // Ticking steps never resolves the incident: only a clean re-check does.
    return HttpResponse.json(inc);
  }),

  // -------------------------------------------------------------- settings
  http.get(`${API}/settings`, () => HttpResponse.json(db.settings)),

  http.patch(`${API}/settings`, async ({ request }) => {
    const allowed = [
      "scanTime",
      "timezone",
      "quietHours",
      "alerts",
      "emailDigest",
      "displayCurrency",
      "theme",
    ];
    const body = await readJson<Schemas["SettingsPatch"]>(request, allowed);
    if (!body || Object.keys(body).length === 0)
      return problem(400, "Nothing to update", "validation_failed");
    if (body.scanTime !== undefined && !TIME.test(body.scanTime))
      return problem(400, "Invalid scan time", "validation_failed");
    if (body.quietHours && (!TIME.test(body.quietHours.start) || !TIME.test(body.quietHours.end))) {
      return problem(400, "Invalid quiet hours", "validation_failed");
    }
    if (body.displayCurrency && !["USD", "INR"].includes(body.displayCurrency))
      return problem(400, "Invalid currency", "validation_failed");
    if (body.theme && !["dark", "light", "system"].includes(body.theme))
      return problem(400, "Invalid theme", "validation_failed");
    if (body.alerts) {
      const a = body.alerts;
      if (
        a.minMonthlyCents !== undefined &&
        (!Number.isSafeInteger(a.minMonthlyCents) || a.minMonthlyCents < 0)
      ) {
        return problem(400, "Threshold must be whole cents", "validation_failed");
      }
      db.settings.alerts = { ...db.settings.alerts, ...a };
    }
    const { alerts: _alerts, ...rest } = body;
    void _alerts;
    db.settings = { ...db.settings, ...rest } as Schemas["Settings"];
    return HttpResponse.json(db.settings);
  }),

  // -------------------------------------------------------------- admin (admin claim; UI flag only in mocks)
  http.get(`${API}/admin/users`, () => HttpResponse.json({ items: ADMIN_USERS, nextCursor: null })),
  http.get(`${API}/admin/overview`, () => HttpResponse.json(buildAdminOverview())),
  http.get(`${API}/admin/wrong-reports`, ({ request }) => {
    const status = new URL(request.url).searchParams.get("status");
    const items = db.wrongReports.filter((r) => !status || r.status === status);
    return HttpResponse.json({ items: [...items].reverse(), nextCursor: null });
  }),
  http.patch(`${API}/admin/wrong-reports/:reportId`, async ({ params, request }) => {
    const r = db.wrongReports.find((x) => x.id === params.reportId);
    if (!r) return notFound();
    const body = await readJson<{ status: Schemas["WrongReportStatus"] }>(request, ["status"]);
    if (!body || !["open", "accepted", "rejected"].includes(body.status))
      return problem(400, "Invalid status", "validation_failed");
    r.status = body.status;
    return HttpResponse.json(r);
  }),
];
