#!/usr/bin/env bash
# Builds every Lambda package twice from clean and fails if any zip differs between the builds.
# The CDK asset hash is the zip's hash, so a non-reproducible build makes every deploy publish
# new Lambda versions with no code change (docs/NOTES.md, 2026-11-22).
# Run: bash scripts/check-reproducible-lambdas.sh
set -euo pipefail
cd "$(dirname "$0")/.."

MODULES=(api scanner ai notifier)
TASKS=()
for m in "${MODULES[@]}"; do TASKS+=(":services:$m:lambdaZip"); done

hashes() {
  for m in "${MODULES[@]}"; do
    f="services/$m/build/distributions/$m-lambda.zip"
    printf '%s  %s\n' "$(shasum -a 256 "$f" | cut -d' ' -f1)" "$f"
  done
}

build() {
  # clean + no build cache + rerun: every archive, including the bundled module jars, is
  # written again with a later wall-clock time, so stored timestamps would show up.
  ./gradlew --quiet clean "${TASKS[@]}" --no-build-cache --rerun-tasks
}

first=$(mktemp); second=$(mktemp)
trap 'rm -f "$first" "$second"' EXIT

build
hashes | tee "$first"
# Zip timestamps have 2-second resolution; make sure the second build is in a later slot.
sleep 3
build
hashes > "$second"

if diff -u "$first" "$second"; then
  echo "OK: two clean builds produced identical Lambda zips."
else
  echo "FAIL: Lambda zips differ between two clean builds (see the diff above)." >&2
  exit 1
fi
