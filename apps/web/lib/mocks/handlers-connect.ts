import { delay, http, HttpResponse } from "msw";
import type { Schemas } from "@/lib/api/client";
import policy from "@/lib/generated/readonly-policy.json";
import { db } from "./db";
import { MOCK_SCANNER_ROLE_ARN } from "./fixtures";

/** Connect AWS mocks: create a pending link, auto-connect, manual verify, callback. */
const API = "*/v1";
const HOUR = 3_600_000;
const MAX_LINKS = 3;

function problem(status: number, title: string, code?: string) {
  return HttpResponse.json(
    { type: "about:blank", title, status, ...(code ? { code } : {}) },
    { status, headers: { "Content-Type": "application/problem+json" } },
  );
}

const randomId = (len: number) => {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
  const bytes = crypto.getRandomValues(new Uint8Array(len));
  return Array.from(bytes, (b) => alphabet[b % alphabet.length]).join("");
};

/** The account the mock stack "connects" to. */
const NEW_ACCOUNT = { accountId: "778800441122", alias: "student-project" };

function connect(link: Schemas["Link"], accountId = NEW_ACCOUNT.accountId) {
  link.status = "connected";
  link.accountId = accountId;
  link.accountAlias = NEW_ACCOUNT.alias;
}

/** Pending links connect by themselves once the mock "stack" has had time to finish. */
function maybeAutoConnect(link: Schemas["Link"]) {
  const created = db.linkCreatedAt.get(link.id);
  if (
    link.status === "pending" &&
    created !== undefined &&
    Date.now() - created >= db.connectDelayMs
  ) {
    connect(link);
  }
}

export const connectHandlers = [
  http.post(`${API}/links`, async ({ request }) => {
    let body: Schemas["CreateLinkRequest"] | null = null;
    try {
      body = (await request.json()) as Schemas["CreateLinkRequest"];
    } catch {
      /* invalid JSON */
    }
    if (
      !body ||
      Object.keys(body).some((k) => k !== "label") ||
      !["personal", "project", "team"].includes(body.label)
    ) {
      return problem(400, "label must be personal, project or team", "validation_failed");
    }
    if (db.links.length >= MAX_LINKS)
      return problem(409, "You can link up to 3 AWS accounts", "link_limit");

    const id = crypto.randomUUID();
    const suffix = randomId(6).toLowerCase();
    const externalId = `bc_${randomId(40)}`;
    const roleName = `BurnCheckReadOnly-${suffix}`;
    const quick = new URL("https://console.aws.amazon.com/cloudformation/home");
    quick.searchParams.set("region", "us-east-1");
    const params = new URLSearchParams({
      templateURL: "https://burncheck-templates.s3.amazonaws.com/burncheck-readonly.yaml",
      stackName: roleName,
      param_ExternalId: externalId,
      param_LinkSuffix: suffix,
      param_BurnCheckUserEmail: "student@example.com",
      param_BurnCheckScannerRoleArn: MOCK_SCANNER_ROLE_ARN,
    });
    const link: Schemas["Link"] = {
      id,
      label: body.label,
      accountId: null,
      accountAlias: null,
      status: "pending",
      externalId,
      roleName,
      scannerRoleArn: MOCK_SCANNER_ROLE_ARN,
      quickCreateUrl: `${quick.toString()}#/stacks/quickcreate?${params}`,
      templateSha256: policy.sha256,
      createdAt: new Date().toISOString(),
      lastScanAt: null,
      consecutiveFailures: 0,
    };
    db.links.push(link);
    db.linkCreatedAt.set(id, Date.now());
    return HttpResponse.json(link, { status: 201 });
  }),

  http.get(`${API}/links/:linkId`, ({ params }) => {
    const link = db.links.find((l) => l.id === params.linkId);
    if (!link) return problem(404, "Not found", "not_found");
    maybeAutoConnect(link);
    return HttpResponse.json(link);
  }),

  http.post(`${API}/links/:linkId/verify`, async ({ params, request }) => {
    const link = db.links.find((l) => l.id === params.linkId);
    if (!link) return problem(404, "Not found", "not_found");
    let accountId: unknown;
    try {
      const body = (await request.json()) as Record<string, unknown>;
      if (Object.keys(body).some((k) => k !== "accountId")) throw new Error("unknown field");
      accountId = body.accountId;
    } catch {
      return problem(400, "accountId must be 12 digits", "validation_failed");
    }
    if (typeof accountId !== "string" || !/^\d{12}$/.test(accountId)) {
      return problem(400, "accountId must be 12 digits", "validation_failed");
    }
    // 5 verifies per hour per user (SPEC loophole 16).
    const now = Date.now();
    db.verifyAttempts = db.verifyAttempts.filter((t) => now - t < HOUR);
    if (db.verifyAttempts.length >= 5) {
      return new HttpResponse(
        JSON.stringify({
          type: "about:blank",
          title: "Too many attempts",
          status: 429,
          code: "rate_limited",
        }),
        {
          status: 429,
          headers: { "Content-Type": "application/problem+json", "Retry-After": "3600" },
        },
      );
    }
    db.verifyAttempts.push(now);
    await delay(1200); // the real API retries AssumeRole for up to 30 s (IAM propagation)
    // One generic error for every failure, so verify can't be used as an oracle.
    if (accountId === "000000000000") {
      return problem(422, "We couldn't connect to that account", "verify_failed");
    }
    connect(link, accountId);
    return HttpResponse.json(link);
  }),

  // Called by the student's CloudFormation stack: unauthenticated, always 202.
  http.post(`${API}/links/callback`, async ({ request }) => {
    try {
      const body = (await request.json()) as { externalId?: string };
      const link = db.links.find((l) => l.externalId === body.externalId && l.status === "pending");
      if (link) connect(link);
    } catch {
      /* ignore: same response either way */
    }
    return new HttpResponse(null, { status: 202 });
  }),
];
