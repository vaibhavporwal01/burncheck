import { setupWorker } from "msw/browser";
import { handlers } from "./handlers";

export const worker = setupWorker(...handlers);

let starting: Promise<unknown> | null = null;

/**
 * Start the worker once per page. MockProvider remounts on client navigation between
 * layouts (/app -> /connect), and a second worker.start() never resolves.
 */
export function startWorker(): Promise<unknown> {
  starting ??= worker.start({ onUnhandledFrame: "bypass", quiet: true });
  return starting;
}
