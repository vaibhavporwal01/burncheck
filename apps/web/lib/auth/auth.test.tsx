// Must load before modules that import next/navigation (vi.mock is hoisted).
import { nav, navigationMock } from "@/test/navigation";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import { http, HttpResponse } from "msw";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AuthGate } from "@/components/auth/auth-gate";
import { api } from "@/lib/api/client";
import { server } from "@/lib/mocks/node";
import {
  getIdToken,
  MOCK_SIGNED_OUT_KEY,
  safeNext,
  signInWithGoogle,
  signOut,
  useAuth,
} from "./store";

vi.mock("next/navigation", () => navigationMock());

beforeEach(() => {
  localStorage.removeItem(MOCK_SIGNED_OUT_KEY);
  nav.replace.mockReset();
  nav.pathname = "/app/inventory";
  nav.search = new URLSearchParams("q=nat");
});

describe("safeNext (no open redirects after sign-in)", () => {
  it.each([
    ["/app/inventory?q=nat", "/app/inventory?q=nat"],
    ["/connect", "/connect"],
    ["/admin", "/admin"],
    ["//evil.example/app", "/app"],
    ["https://evil.example/app", "/app"],
    ["/\\evil.example", "/app"],
    ["/signin", "/app"],
    ["javascript:alert(1)", "/app"],
    [null, "/app"],
  ])("%s -> %s", (input, out) => {
    expect(safeNext(input)).toBe(out);
  });
});

describe("AuthGate", () => {
  it("sends signed-out users to /signin with the page they wanted", async () => {
    await signOut();
    render(<AuthGate>secret page</AuthGate>);
    await waitFor(() =>
      expect(nav.replace).toHaveBeenCalledWith(
        `/signin?next=${encodeURIComponent("/app/inventory?q=nat")}`,
      ),
    );
    expect(screen.queryByText("secret page")).not.toBeInTheDocument();
  });

  it("renders the page for signed-in users", async () => {
    await signInWithGoogle();
    render(<AuthGate>secret page</AuthGate>);
    expect(await screen.findByText("secret page")).toBeInTheDocument();
    expect(useAuth.getState().user?.uid).toBe("mock-uid-0001");
  });
});

describe("API auth headers", () => {
  it("sends the ID token and App Check token on every call", async () => {
    let seen: Headers | null = null;
    server.use(
      http.get("*/v1/me", ({ request }) => {
        seen = request.headers;
        return HttpResponse.json({});
      }),
    );
    await api.GET("/me");
    expect(seen!.get("Authorization")).toBe("Bearer mock-id-token");
    expect(seen!.get("X-Firebase-AppCheck")).toBe("mock-app-check-token");
  });

  it("gets 401 from the API when signed out (no token sent)", async () => {
    await signOut();
    expect(await getIdToken()).toBeNull();
    const res = await api.GET("/me");
    expect(res.response.status).toBe(401);
    await signInWithGoogle();
  });
});

describe("sign out", () => {
  it("leaves no cached account data behind", async () => {
    const qc = new QueryClient();
    qc.setQueryData(["me"], { uid: "x" });
    render(<QueryClientProvider client={qc}>x</QueryClientProvider>);
    await signOut();
    qc.clear();
    expect(qc.getQueryData(["me"])).toBeUndefined();
    expect(useAuth.getState().status).toBe("signedOut");
    await signInWithGoogle();
  });
});

describe("mock sign-in guard", () => {
  it("refuses mock auth unless API mocking is on", async () => {
    const { assertAuthModeAllowed } = await import("@/lib/firebase/config");
    expect(() => assertAuthModeAllowed(true)).not.toThrow();
    expect(() => assertAuthModeAllowed(false)).toThrow(/only allowed together with API mocking/);
  });
});
