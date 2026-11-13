// Fails if a production build turns on the App Check debug provider (SPEC loophole 18).
// The Firebase SDK only *reads* FIREBASE_APPCHECK_DEBUG_TOKEN; any assignment in the
// shipped JavaScript means debug attestation leaked into a release build.
import { readdirSync, readFileSync, statSync } from "node:fs";
import { join } from "node:path";

const root = join(process.cwd(), ".next", "static");
const ASSIGN = /FIREBASE_APPCHECK_DEBUG_TOKEN\s*=(?!=)/;
const offenders = [];
function walk(dir) {
  for (const name of readdirSync(dir)) {
    const p = join(dir, name);
    if (statSync(p).isDirectory()) walk(p);
    else if (p.endsWith(".js") && ASSIGN.test(readFileSync(p, "utf8"))) offenders.push(p);
  }
}
walk(root);
if (offenders.length) {
  console.error(
    "App Check debug token is enabled in the production build:\n" + offenders.join("\n"),
  );
  process.exit(1);
}
console.log("Release check passed: no App Check debug token in the production build.");
