/** Formatting helpers for non-money values. Money always goes through lib/money.ts. */

/** "482100007731" -> "4821 •••• 7731". Never show a full account id in chrome. */
export function maskAccountId(accountId: string | null | undefined): string {
  if (!accountId) return "not connected";
  return `${accountId.slice(0, 4)} •••• ${accountId.slice(-4)}`;
}

const MIN = 60_000;
const HOUR = 60 * MIN;
const DAY = 24 * HOUR;

/** "just now", "4 min ago", "3 h ago", "9 days ago". */
export function timeAgo(iso: string, now: number = Date.now()): string {
  const diff = Math.max(0, now - new Date(iso).getTime());
  if (diff < MIN) return "just now";
  if (diff < HOUR) return `${Math.floor(diff / MIN)} min ago`;
  if (diff < DAY) return `${Math.floor(diff / HOUR)} h ago`;
  const days = Math.floor(diff / DAY);
  return `${days} ${days === 1 ? "day" : "days"} ago`;
}

/** Compact age for tables: "9d", "5h", "<1h". */
export function ageShort(iso: string | null | undefined, now: number = Date.now()): string {
  if (!iso) return "—";
  const diff = Math.max(0, now - new Date(iso).getTime());
  if (diff >= DAY) return `${Math.floor(diff / DAY)}d`;
  if (diff >= HOUR) return `${Math.floor(diff / HOUR)}h`;
  return "<1h";
}

/** "Nov 3" */
export function shortDate(iso: string): string {
  return new Date(iso).toLocaleDateString("en-US", {
    month: "short",
    day: "numeric",
    timeZone: "UTC",
  });
}

/** "Nov 3, 14:22" in the viewer's time zone. */
export function dateTime(iso: string): string {
  return new Date(iso).toLocaleString("en-US", {
    month: "short",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  });
}

/** "bc_9Kx2Qm…4T" style: enough to recognise, not enough to read over a shoulder. */
export function maskExternalId(id: string): string {
  return id.length <= 12 ? id : `${id.slice(0, 7)}…${id.slice(-4)}`;
}
