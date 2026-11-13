"use client";

import {
  keepPreviousData,
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import { api, newIdempotencyKey, unwrap, type Schemas } from "./client";

/** Query keys. Everything account-scoped includes the link id. */
export const qk = {
  me: ["me"] as const,
  fx: ["fx"] as const,
  report: (linkId: string) => ["report", linkId] as const,
  runway: (linkId: string) => ["runway", linkId] as const,
  history: (linkId: string, range: string) => ["history", linkId, range] as const,
  findings: (linkId: string, params: object) => ["findings", linkId, params] as const,
  finding: (id: string) => ["finding", id] as const,
  inventory: (linkId: string, params: object) => ["inventory", linkId, params] as const,
};

export function useMe() {
  return useQuery({ queryKey: qk.me, queryFn: () => unwrap(api.GET("/me")) });
}

/** The active AWS link id, or undefined while /me loads. */
export function useLinkId(): string | undefined {
  return useMe().data?.activeLinkId ?? undefined;
}

export function useActiveLink() {
  const me = useMe();
  const link = me.data?.links.find((l) => l.id === me.data?.activeLinkId) ?? me.data?.links[0];
  return { ...me, link };
}

export function useFxRate() {
  return useQuery({
    queryKey: qk.fx,
    queryFn: () => unwrap(api.GET("/fx/usd-inr")),
    staleTime: 60 * 60_000,
  });
}

export function useReport() {
  const linkId = useLinkId();
  return useQuery({
    queryKey: qk.report(linkId ?? ""),
    queryFn: () => unwrap(api.GET("/reports/latest", { params: { query: { linkId: linkId! } } })),
    enabled: !!linkId,
  });
}

export function useRunway() {
  const linkId = useLinkId();
  return useQuery({
    queryKey: qk.runway(linkId ?? ""),
    queryFn: () => unwrap(api.GET("/credits/runway", { params: { query: { linkId: linkId! } } })),
    enabled: !!linkId,
  });
}

export function useHistory(range: "30d" | "90d" | "12m" = "30d") {
  const linkId = useLinkId();
  return useQuery({
    queryKey: qk.history(linkId ?? "", range),
    queryFn: () => unwrap(api.GET("/history", { params: { query: { linkId: linkId!, range } } })),
    enabled: !!linkId,
  });
}

export interface FindingsParams {
  status?: Schemas["FindingStatus"][];
  severity?: Schemas["Severity"][];
  category?: Schemas["FindingCategory"];
  sort?: "cost" | "severity" | "newest";
}

/** First 100 findings matching the filters (an account has a few dozen at most). */
export function useFindings(params: FindingsParams = {}) {
  const linkId = useLinkId();
  return useQuery({
    queryKey: qk.findings(linkId ?? "", params),
    queryFn: () =>
      unwrap(
        api.GET("/findings", {
          params: { query: { linkId: linkId!, limit: 100, ...params } },
        }),
      ),
    enabled: !!linkId,
    placeholderData: keepPreviousData,
  });
}

export function useFinding(id: string) {
  return useQuery({
    queryKey: qk.finding(id),
    queryFn: () =>
      unwrap(api.GET("/findings/{findingId}", { params: { path: { findingId: id } } })),
  });
}

/** Refresh everything a finding change can affect (report, lists, history, inventory). */
function useInvalidateAccount() {
  const qc = useQueryClient();
  return (finding?: Schemas["Finding"]) => {
    if (finding) qc.setQueryData(qk.finding(finding.id), finding);
    for (const key of ["report", "findings", "history", "inventory", "runway"]) {
      void qc.invalidateQueries({ queryKey: [key] });
    }
  };
}

/** "I fixed it, re-check": the only path to Fixed. One Idempotency-Key per click. */
export function useRecheck(findingId: string) {
  const invalidate = useInvalidateAccount();
  return useMutation({
    mutationFn: () =>
      unwrap(
        api.POST("/findings/{findingId}/recheck", {
          params: { path: { findingId }, header: { "Idempotency-Key": newIdempotencyKey() } },
        }),
      ),
    onSuccess: (res) => invalidate(res.finding),
  });
}

export function useSnooze(findingId: string) {
  const invalidate = useInvalidateAccount();
  return useMutation({
    mutationFn: (reason: string) =>
      unwrap(
        api.POST("/findings/{findingId}/snooze", {
          params: { path: { findingId } },
          body: { reason },
        }),
      ),
    onSuccess: (f) => invalidate(f),
  });
}

export function useReportWrongFinding(findingId: string) {
  return useMutation({
    mutationFn: (body: Schemas["WrongFindingReportRequest"]) =>
      unwrap(
        api.POST("/findings/{findingId}/wrong-reports", {
          params: { path: { findingId } },
          body,
        }),
      ),
  });
}

export function useTriggerScan() {
  const linkId = useLinkId();
  return useMutation({
    mutationFn: () =>
      unwrap(
        api.POST("/scans", {
          params: { header: { "Idempotency-Key": newIdempotencyKey() } },
          body: { linkId: linkId! },
        }),
      ),
  });
}

export interface InventoryParams {
  service?: string[];
  region?: string[];
  q?: string;
  sort?: "cost_desc" | "cost_asc" | "name" | "region" | "service" | "newest";
}

export function useInventory(params: InventoryParams) {
  const linkId = useLinkId();
  return useInfiniteQuery({
    queryKey: qk.inventory(linkId ?? "", params),
    queryFn: ({ pageParam }) =>
      unwrap(
        api.GET("/inventory", {
          params: {
            query: {
              linkId: linkId!,
              limit: 50,
              ...(params.service?.length ? { service: params.service } : {}),
              ...(params.region?.length ? { region: params.region } : {}),
              ...(params.q ? { q: params.q } : {}),
              ...(params.sort ? { sort: params.sort } : {}),
              ...(pageParam ? { cursor: pageParam } : {}),
            },
          },
        }),
      ),
    initialPageParam: null as string | null,
    getNextPageParam: (last) => last.nextCursor,
    enabled: !!linkId,
    placeholderData: keepPreviousData,
  });
}

export async function sendChat(req: Schemas["ChatRequest"]): Promise<Schemas["ChatResponse"]> {
  return unwrap(api.POST("/ai/chat", { body: req }));
}

// ------------------------------------------------------------------ prompt 5

/** Tutorial cost preview (POST /ai/preview). */
export function usePreview() {
  return useMutation({
    mutationFn: (body: Schemas["TutorialPreviewRequest"]) =>
      unwrap(api.POST("/ai/preview", { body })),
  });
}

export function usePlans() {
  return useQuery({ queryKey: ["plans"], queryFn: () => unwrap(api.GET("/plans")) });
}

export function useSavePlan() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: Schemas["SavePlanRequest"]) => unwrap(api.POST("/plans", { body })),
    onSuccess: () => void qc.invalidateQueries({ queryKey: ["plans"] }),
  });
}

/** Run a teardown check (optionally against a saved plan). One Idempotency-Key per click. */
export function useStartTeardown() {
  const linkId = useLinkId();
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (planId?: string) =>
      unwrap(
        api.POST("/teardown", {
          params: { header: { "Idempotency-Key": newIdempotencyKey() } },
          body: { linkId: linkId!, ...(planId ? { planId } : {}) },
        }),
      ),
    onSuccess: (t) => qc.setQueryData(["teardown", t.id], t),
  });
}

export function useTeardown(id: string | null) {
  return useQuery({
    queryKey: ["teardown", id],
    queryFn: () =>
      unwrap(api.GET("/teardown/{teardownId}", { params: { path: { teardownId: id! } } })),
    enabled: !!id,
  });
}

export function useIncidents() {
  const linkId = useLinkId();
  return useQuery({
    queryKey: ["incidents", linkId],
    queryFn: () => unwrap(api.GET("/act-now", { params: { query: { linkId: linkId! } } })),
    enabled: !!linkId,
  });
}

export function useUpdateIncidentStep(incidentId: string) {
  const qc = useQueryClient();
  const linkId = useLinkId();
  return useMutation({
    mutationFn: ({ stepId, done }: { stepId: string; done: boolean }) =>
      unwrap(
        api.PATCH("/act-now/{incidentId}/steps/{stepId}", {
          params: { path: { incidentId, stepId } },
          body: { done },
        }),
      ),
    onSuccess: (inc) =>
      qc.setQueryData<Schemas["Incident"][] | { items: Schemas["Incident"][] }>(
        ["incidents", linkId],
        (old) =>
          old && "items" in old
            ? { items: old.items.map((i) => (i.id === inc.id ? inc : i)) }
            : old,
      ),
  });
}

export function useSettings() {
  return useQuery({ queryKey: ["settings"], queryFn: () => unwrap(api.GET("/settings")) });
}

export function useUpdateSettings() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: Schemas["SettingsPatch"]) => unwrap(api.PATCH("/settings", { body })),
    onSuccess: (s) => qc.setQueryData(["settings"], s),
  });
}

export function useProjects() {
  const linkId = useLinkId();
  return useQuery({
    queryKey: ["inventory", "projects", linkId],
    queryFn: () =>
      unwrap(api.GET("/inventory/projects", { params: { query: { linkId: linkId! } } })),
    enabled: !!linkId,
  });
}

export function useConversation(id: string | null) {
  return useQuery({
    queryKey: ["conversation", id],
    queryFn: () =>
      unwrap(
        api.GET("/ai/conversations/{conversationId}", {
          params: { path: { conversationId: id! } },
        }),
      ),
    enabled: !!id,
  });
}

export function useAdminOverview(enabled: boolean) {
  return useQuery({
    queryKey: ["admin", "overview"],
    queryFn: () => unwrap(api.GET("/admin/overview")),
    enabled,
  });
}

export function useAdminUsers(enabled: boolean) {
  return useQuery({
    queryKey: ["admin", "users"],
    queryFn: () => unwrap(api.GET("/admin/users", { params: { query: { limit: 100 } } })),
    enabled,
  });
}

export function useWrongReports(enabled: boolean) {
  return useQuery({
    queryKey: ["admin", "wrong-reports"],
    queryFn: () => unwrap(api.GET("/admin/wrong-reports", { params: { query: { limit: 100 } } })),
    enabled,
  });
}

export function useUpdateWrongReport() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, status }: { id: string; status: Schemas["WrongReportStatus"] }) =>
      unwrap(
        api.PATCH("/admin/wrong-reports/{reportId}", {
          params: { path: { reportId: id } },
          body: { status },
        }),
      ),
    onSuccess: () => void qc.invalidateQueries({ queryKey: ["admin", "wrong-reports"] }),
  });
}

export function useLinks() {
  return useQuery({ queryKey: ["links"], queryFn: () => unwrap(api.GET("/links")) });
}

export function useDeleteLink() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (linkId: string) =>
      unwrap(api.DELETE("/links/{linkId}", { params: { path: { linkId } } })),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ["links"] });
      void qc.invalidateQueries({ queryKey: qk.me });
    },
  });
}

export function useDeleteAccount() {
  return useMutation({ mutationFn: () => unwrap(api.DELETE("/me")) });
}

// ------------------------------------------------------------------ prompt 6: connect

/** How often Connect polls a pending link, and when to offer the manual fallback. */
export const connectTiming = { pollMs: 5_000, fallbackAfterMs: 120_000 };

export function useCreateLink() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (label: Schemas["LinkLabel"]) => unwrap(api.POST("/links", { body: { label } })),
    onSuccess: (link) => {
      qc.setQueryData(["link", link.id], link);
      void qc.invalidateQueries({ queryKey: ["links"] });
    },
  });
}

/** A link, polled while it is still pending (waiting for the stack). */
export function useLink(id: string | null) {
  return useQuery({
    queryKey: ["link", id],
    queryFn: () => unwrap(api.GET("/links/{linkId}", { params: { path: { linkId: id! } } })),
    enabled: !!id,
    refetchInterval: (q) => (q.state.data?.status === "pending" ? connectTiming.pollMs : false),
  });
}

export function useVerifyLink(id: string | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (accountId: string) =>
      unwrap(
        api.POST("/links/{linkId}/verify", {
          params: { path: { linkId: id! } },
          body: { accountId },
        }),
      ),
    onSuccess: (link) => qc.setQueryData(["link", link.id], link),
  });
}

/** POST /scans for a specific link (the first scan right after connecting). */
export function useStartScan() {
  return useMutation({
    mutationFn: (linkId: string) =>
      unwrap(
        api.POST("/scans", {
          params: { header: { "Idempotency-Key": newIdempotencyKey() } },
          body: { linkId },
        }),
      ),
  });
}

export function useScan(id: string | null) {
  return useQuery({
    queryKey: ["scan", id],
    queryFn: () => unwrap(api.GET("/scans/{scanId}", { params: { path: { scanId: id! } } })),
    enabled: !!id,
  });
}
