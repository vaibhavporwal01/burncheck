import { describe, expect, it } from "vitest";
import { isActive, titleForPath } from "@/components/shell/nav";
import { contextFromPath, SUGGESTIONS } from "./context";

describe("contextFromPath", () => {
  it.each([
    ["/app", { page: "home" }],
    ["/app/inventory", { page: "inventory" }],
    ["/app/act-now", { page: "act_now" }],
    ["/admin", { page: "admin" }],
    [
      "/app/findings/0b6e1d3a-2f4c-4a8e-9d17-5c3b2a1f0e01",
      { page: "finding", findingId: "0b6e1d3a-2f4c-4a8e-9d17-5c3b2a1f0e01" },
    ],
  ])("%s -> %o", (path, ctx) => {
    expect(contextFromPath(path)).toEqual(ctx);
  });

  it("never sends a non-UUID id as context", () => {
    expect(contextFromPath("/app/findings/not-a-uuid")).toEqual({ page: "home" });
  });

  it("has 2 to 4 suggestions for every page", () => {
    for (const list of Object.values(SUGGESTIONS)) {
      expect(list.length).toBeGreaterThanOrEqual(2);
      expect(list.length).toBeLessThanOrEqual(4);
    }
  });
});

describe("shell nav", () => {
  it("marks Home active for finding detail", () => {
    expect(isActive("/app", "/app/findings/x")).toBe(true);
    expect(isActive("/app", "/app/inventory")).toBe(false);
  });

  it("titles the breadcrumb", () => {
    expect(titleForPath("/app")).toBe("Home");
    expect(titleForPath("/app/inventory")).toBe("Inventory");
    expect(titleForPath("/app/findings/abc")).toBe("Finding");
    expect(titleForPath("/admin")).toBe("Admin");
  });
});
