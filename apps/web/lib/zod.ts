import { z } from "zod";

// Zod 4 probes `new Function("")` to enable a faster parser, which our CSP blocks (no
// 'unsafe-eval', ADR 0002) and reports as a violation. Turn the probe off before any schema
// is built. Import z from here, never from "zod" directly (enforced by ESLint).
z.config({ jitless: true });

export { z };
