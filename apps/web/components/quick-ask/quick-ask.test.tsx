import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Tooltip } from "radix-ui";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { Schemas } from "@/lib/api/client";
import { chatTransport, useQuickAskStore } from "@/lib/stores/quick-ask";
import { QuickAsk } from "./quick-ask";

const nav = vi.hoisted(() => ({ pathname: "/app" }));
vi.mock("next/navigation", () => ({ usePathname: () => nav.pathname }));

function renderQA() {
  return render(
    <Tooltip.Provider>
      <QuickAsk />
    </Tooltip.Provider>,
  );
}

function reply(content: string): Schemas["ChatResponse"] {
  const base = {
    createdAt: "2026-11-13T00:00:00Z",
    citations: [],
    actions: [],
    generalKnowledge: false,
  };
  return {
    conversationId: "11111111-1111-4111-8111-111111111111",
    userMessage: { ...base, id: "u1", role: "user", content: "q" },
    reply: { ...base, id: "a1", role: "assistant", content },
  };
}

const realSend = chatTransport.send;

beforeEach(() => {
  nav.pathname = "/app";
  useQuickAskStore.setState({
    open: false,
    contextRemoved: false,
    messages: [],
    pending: false,
    error: null,
    conversationId: null,
  });
});
afterEach(() => {
  chatTransport.send = realSend;
});

describe("Quick Ask", () => {
  it("opens with Ctrl+J, closes with Esc and returns focus to the launcher", async () => {
    const user = userEvent.setup();
    renderQA();
    const launcher = screen.getByRole("button", { name: /Ask BurnCheck/ });

    await user.keyboard("{Control>}j{/Control}");
    const dialog = await screen.findByRole("dialog", { name: "Ask BurnCheck" });
    expect(dialog).toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: "Message" })).toHaveFocus();

    await user.keyboard("{Escape}");
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(launcher).toHaveFocus();
  });

  it("also opens with Cmd+J", async () => {
    const user = userEvent.setup();
    renderQA();
    await user.keyboard("{Meta>}j{/Meta}");
    expect(await screen.findByRole("dialog")).toBeInTheDocument();
  });

  it("is not rendered on the full Ask page", () => {
    nav.pathname = "/app/ask";
    renderQA();
    expect(screen.queryByRole("button", { name: /Ask BurnCheck/ })).not.toBeInTheDocument();
  });

  it("shows page-aware suggestions and the context chip", async () => {
    nav.pathname = "/app/history";
    const user = userEvent.setup();
    renderQA();
    await user.click(screen.getByRole("button", { name: /Ask BurnCheck/ }));
    expect(screen.getByTestId("quick-ask-context")).toHaveTextContent("Sees: History");
    expect(
      screen.getByRole("button", { name: "Why did my credits drop this week?" }),
    ).toBeInTheDocument();
  });

  it("shows a thinking state, then the full answer, sending the page context", async () => {
    let resolve!: (r: Schemas["ChatResponse"]) => void;
    const send = vi.fn(() => new Promise<Schemas["ChatResponse"]>((r) => (resolve = r)));
    chatTransport.send = send;
    const user = userEvent.setup();
    renderQA();
    await user.click(screen.getByRole("button", { name: /Ask BurnCheck/ }));

    await user.type(screen.getByRole("textbox", { name: "Message" }), "what costs most?{Enter}");
    expect(screen.getByRole("status")).toHaveTextContent("Thinking");
    expect(send).toHaveBeenCalledWith(
      expect.objectContaining({ message: "what costs most?", context: { page: "home" } }),
    );

    await act(async () => resolve(reply("The EKS cluster.")));
    expect(await screen.findByText("The EKS cluster.")).toBeInTheDocument();
    expect(screen.queryByRole("status")).not.toBeInTheDocument();
  });

  it("Shift+Enter adds a new line instead of sending", async () => {
    const send = vi.fn();
    chatTransport.send = send;
    const user = userEvent.setup();
    renderQA();
    await user.click(screen.getByRole("button", { name: /Ask BurnCheck/ }));
    const box = screen.getByRole("textbox", { name: "Message" });
    await user.type(box, "line one{Shift>}{Enter}{/Shift}line two");
    expect(box).toHaveValue("line one\nline two");
    expect(send).not.toHaveBeenCalled();
  });

  it("sends context: null after the user removes the chip", async () => {
    const send = vi.fn(async () => reply("ok"));
    chatTransport.send = send;
    const user = userEvent.setup();
    renderQA();
    await user.click(screen.getByRole("button", { name: /Ask BurnCheck/ }));
    await user.click(screen.getByRole("button", { name: "Remove page context" }));
    await user.click(screen.getByRole("button", { name: "What should I fix first?" }));
    expect(send).toHaveBeenCalledWith(expect.objectContaining({ context: null }));
  });

  it("renders assistant text as text, never HTML", async () => {
    chatTransport.send = vi.fn(async () => reply('<img src=x onerror="alert(1)">'));
    const user = userEvent.setup();
    const { container } = renderQA();
    await user.click(screen.getByRole("button", { name: /Ask BurnCheck/ }));
    await user.click(screen.getByRole("button", { name: "What should I fix first?" }));
    expect(await screen.findByText('<img src=x onerror="alert(1)">')).toBeInTheDocument();
    expect(document.querySelector("img[src=x]")).toBeNull();
    expect(container).toBeTruthy();
  });
});
