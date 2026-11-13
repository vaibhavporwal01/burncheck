"use client";

import { EyeOff, Flag } from "lucide-react";
import { useId, useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogFooter, DialogTrigger } from "@/components/ui/dialog";
import { toast } from "@/components/ui/toast";
import { useReportWrongFinding, useSnooze } from "@/lib/api/hooks";
import { snoozeSchema, wrongReportSchema } from "@/lib/validation";
import { cn } from "@/lib/utils";

const PRESETS = ["My project server", "Needed for a class", "I'm using it this week"];

const fieldClass =
  "w-full rounded-button border border-strong bg-inset px-3 py-2 text-body-m text-primary outline-none placeholder:text-tertiary focus:border-blue aria-invalid:border-red";

/** "Mark as expected": a snooze with a reason. It never marks the finding Fixed. */
export function SnoozeDialog({ findingId, disabled }: { findingId: string; disabled?: boolean }) {
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState("");
  const [error, setError] = useState<string | null>(null);
  const snooze = useSnooze(findingId);
  const inputId = useId();
  const errorId = useId();

  function submit(e: React.FormEvent) {
    e.preventDefault();
    const parsed = snoozeSchema.safeParse({ reason });
    if (!parsed.success) {
      setError(parsed.error.issues[0]?.message ?? "Invalid reason");
      return;
    }
    setError(null);
    snooze.mutate(parsed.data.reason, {
      onSuccess: () => {
        setOpen(false);
        setReason("");
        toast.success("Marked as expected", {
          description: "We'll stop alerting about it. It stays visible here.",
        });
      },
      onError: () => setError("Couldn't save. Try again."),
    });
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button variant="ghost" disabled={disabled}>
          <EyeOff aria-hidden strokeWidth={1.75} />
          Mark as expected
        </Button>
      </DialogTrigger>
      <DialogContent
        title="Mark as expected"
        description="Use this when you are keeping the resource on purpose. It is not the same as fixing it."
      >
        <form onSubmit={submit} className="flex flex-col gap-3" noValidate>
          <label htmlFor={inputId} className="text-label-m text-primary">
            Why is it expected?
          </label>
          <input
            id={inputId}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            maxLength={200}
            placeholder="For example: my project server"
            aria-invalid={error ? true : undefined}
            aria-describedby={error ? errorId : undefined}
            className={fieldClass}
            autoFocus
          />
          <div className="flex flex-wrap gap-1.5">
            {PRESETS.map((p) => (
              <button
                key={p}
                type="button"
                onClick={() => setReason(p)}
                className="cursor-pointer rounded-button border border-subtle px-2.5 py-1 text-label-s text-secondary hover:border-strong hover:text-primary"
              >
                {p}
              </button>
            ))}
          </div>
          {error ? (
            <p id={errorId} role="alert" className="text-body-s text-red-text">
              {error}
            </p>
          ) : null}
          <DialogFooter>
            <Button variant="ghost" onClick={() => setOpen(false)}>
              Cancel
            </Button>
            <Button variant="primary" type="submit" disabled={snooze.isPending}>
              {snooze.isPending ? "Saving…" : "Mark as expected"}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}

/** "Report a wrong finding": check id and region go to the admin review queue. */
export function ReportWrongDialog({ findingId }: { findingId: string }) {
  const [open, setOpen] = useState(false);
  const [note, setNote] = useState("");
  const [includeName, setIncludeName] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const report = useReportWrongFinding(findingId);
  const noteId = useId();
  const errorId = useId();

  function submit(e: React.FormEvent) {
    e.preventDefault();
    const parsed = wrongReportSchema.safeParse({ note, includeResourceName: includeName });
    if (!parsed.success) {
      setError(parsed.error.issues[0]?.message ?? "Invalid note");
      return;
    }
    setError(null);
    report.mutate(parsed.data, {
      onSuccess: () => {
        setOpen(false);
        setNote("");
        setIncludeName(false);
        toast.success("Thanks, we'll review it", {
          description: "Reports help us fix checks for everyone.",
        });
      },
      onError: () => setError("Couldn't send. Try again."),
    });
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button variant="ghost">
          <Flag aria-hidden strokeWidth={1.75} />
          Report wrong finding
        </Button>
      </DialogTrigger>
      <DialogContent
        title="Report a wrong finding"
        description="We send the check and region. Resource names stay private unless you include them."
      >
        <form onSubmit={submit} className="flex flex-col gap-3" noValidate>
          <label htmlFor={noteId} className="text-label-m text-primary">
            What&apos;s wrong? <span className="text-tertiary">(optional)</span>
          </label>
          <textarea
            id={noteId}
            value={note}
            onChange={(e) => setNote(e.target.value)}
            maxLength={1000}
            rows={4}
            placeholder="For example: this volume is attached to a stopped instance"
            aria-invalid={error ? true : undefined}
            aria-describedby={error ? errorId : undefined}
            className={cn(fieldClass, "resize-none")}
          />
          <label className="flex cursor-pointer items-center gap-2 text-body-s text-secondary">
            <input
              type="checkbox"
              checked={includeName}
              onChange={(e) => setIncludeName(e.target.checked)}
              className="size-4 accent-ember"
            />
            Include the resource name
          </label>
          {error ? (
            <p id={errorId} role="alert" className="text-body-s text-red-text">
              {error}
            </p>
          ) : null}
          <DialogFooter>
            <Button variant="ghost" onClick={() => setOpen(false)}>
              Cancel
            </Button>
            <Button variant="primary" type="submit" disabled={report.isPending}>
              {report.isPending ? "Sending…" : "Send report"}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
