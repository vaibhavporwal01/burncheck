import { vi } from "vitest";

/** Shared next/navigation mock state for component tests. */
export const nav = {
  pathname: "/app",
  params: {} as Record<string, string>,
  search: new URLSearchParams(),
  replace: vi.fn(),
  push: vi.fn(),
};

export function navigationMock() {
  return {
    usePathname: () => nav.pathname,
    useParams: () => nav.params,
    useSearchParams: () => nav.search,
    useRouter: () => ({ replace: nav.replace, push: nav.push, prefetch: vi.fn(), back: vi.fn() }),
  };
}
