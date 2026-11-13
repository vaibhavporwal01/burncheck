import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useQuickAskStore } from "@/lib/stores/quick-ask";
import { nav, navigationMock } from "@/test/navigation";
import { renderWithProviders } from "@/test/render";
import { AskScreen } from "./ask-screen";

vi.mock("next/navigation", () => navigationMock());

beforeEach(() => {
  nav.pathname = "/app/ask";
  nav.push.mockClear();
  useQuickAskStore.setState({
    messages: [],
    pending: false,
    error: null,
    conversationId: null,
    quota: null,
  });
});

async function askFirst(user: ReturnType<typeof userEvent.setup>, text: string) {
  const box = screen.getByRole("textbox", { name: "Message" });
  await waitFor(() => expect(screen.getByRole("button", { name: "Send" })).toBeDefined());
  await user.type(box, `${text}{Enter}`);
}

describe("Ask (full chat)", () => {
  it("answers with citations, a tool-call trace and the quota, after a thinking state", async () => {
    const user = userEvent.setup();
    renderWithProviders(<AskScreen />);
    // wait for /me so a link id exists
    await waitFor(() =>
      expect(screen.getByRole("button", { name: /Why did my credits drop/ })).toBeEnabled(),
    );
    await askFirst(user, "why did my credits drop so fast this week?");
    expect(await screen.findByRole("status")).toHaveTextContent("Thinking");
    expect(
      await screen.findByText(/Together they burn \$136 a month/, {}, { timeout: 3000 }),
    ).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /eks-workshop-demo/ })).toBeInTheDocument();
    expect(screen.getByText("get_history(7d)")).toBeInTheDocument();
    expect(screen.getByText("Passed")).toBeInTheDocument();
    expect(screen.getByText("17 of 20 left today")).toBeInTheDocument();
  });

  it("only acts after the user confirms (start teardown checklist)", async () => {
    const user = userEvent.setup();
    renderWithProviders(<AskScreen />);
    await waitFor(() =>
      expect(screen.getByRole("button", { name: /Why did my credits drop/ })).toBeEnabled(),
    );
    await user.click(screen.getByRole("button", { name: /Why did my credits drop/ }));
    const start = await screen.findByRole("button", { name: "Start checklist" }, { timeout: 3000 });
    expect(nav.push).not.toHaveBeenCalled();
    await user.click(start);
    await waitFor(() =>
      expect(nav.push).toHaveBeenCalledWith(expect.stringMatching(/^\/app\/teardown\?id=/)),
    );
  });

  it("shares the conversation with Quick Ask", () => {
    useQuickAskStore.setState({
      messages: [
        {
          id: "m1",
          role: "user",
          content: "asked in Quick Ask",
          createdAt: "2026-11-13T00:00:00Z",
          citations: [],
          actions: [],
          generalKnowledge: false,
        },
      ],
    });
    renderWithProviders(<AskScreen />);
    expect(screen.getByText("asked in Quick Ask")).toBeInTheDocument();
  });
});
