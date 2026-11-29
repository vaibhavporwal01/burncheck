#!/usr/bin/env bash
# Decides whether a push or PR touches anything but docs, so CI can skip the Gradle and web jobs
# for docs-only changes. Skipped jobs report success, so this never blocks a merge.
#
#   scripts/ci/code-changed.sh <base-sha> <head-sha>   prints code=true or code=false
#   scripts/ci/code-changed.sh --classify              reads paths on stdin, same output
#
# Docs are *.md anywhere, docs/** and learn/**, except docs/SPEC.md: services/common reads it in
# ReadOnlyRoleTemplateTest (the role template must equal the SPEC list), so a SPEC change is code.
# Anything uncertain (no base, unknown commit, empty diff) counts as code, so CI runs.
set -euo pipefail

is_docs() {
  case "$1" in
    docs/SPEC.md) return 1 ;;
    *.md | docs/* | learn/*) return 0 ;;
    *) return 1 ;;
  esac
}

classify() {
  local any=false path
  while IFS= read -r path; do
    [ -z "$path" ] && continue
    any=true
    if ! is_docs "$path"; then
      echo "code=true"
      return
    fi
  done
  if $any; then echo "code=false"; else echo "code=true"; fi
}

if [ "${1:-}" = "--classify" ]; then
  classify
  exit 0
fi

base="${1:-}"
head="${2:-}"
zero=0000000000000000000000000000000000000000
if [ -z "$base" ] || [ "$base" = "$zero" ] || [ -z "$head" ] \
  || ! git cat-file -e "$base^{commit}" 2>/dev/null \
  || ! git cat-file -e "$head^{commit}" 2>/dev/null; then
  echo "code=true"
  exit 0
fi

git diff --name-only --no-renames "$base" "$head" | classify
