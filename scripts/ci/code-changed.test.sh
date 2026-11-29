#!/usr/bin/env bash
# Tests for code-changed.sh. Run: bash scripts/ci/code-changed.test.sh
set -euo pipefail
cd "$(dirname "$0")"

fail=0
expect() {
  local want="$1" input="$2" got
  got=$(printf '%b' "$input" | bash ./code-changed.sh --classify)
  if [ "$got" = "code=$want" ]; then
    echo "ok   code=$want  <- $(printf '%b' "$input" | paste -sd ' ' -)"
  else
    echo "FAIL want code=$want, got $got  <- $(printf '%b' "$input" | paste -sd ' ' -)"
    fail=1
  fi
}

expect false 'docs/NOTES.md\n'
expect false 'docs/NOTES.md\ndocs/DECISIONS.md\ndocs/adr/0005-x.md\n'
expect false 'README.md\napps/web/CLAUDE.md\ntemplates/README.md\n'
expect false 'docs/images/flow.png\n'
expect false 'learn/09-scan.md\n'
expect true 'docs/SPEC.md\n'
expect true 'docs/NOTES.md\ndocs/SPEC.md\n'
expect true 'docs/NOTES.md\nservices/scanner/build.gradle.kts\n'
expect true '.github/workflows/ci.yml\n'
expect true 'api/openapi.yaml\n'
expect true 'templates/burncheck-readonly.yaml\n'
expect true 'apps/web/app/page.tsx\n'
expect true 'docs.md.bak\n'
expect true ''

# Unknown or missing commits always mean "run CI".
for args in "" "0000000000000000000000000000000000000000 HEAD" "deadbeef HEAD"; do
  # shellcheck disable=SC2086
  got=$(bash ./code-changed.sh $args)
  if [ "$got" = "code=true" ]; then echo "ok   code=true  <- args '$args'"; else echo "FAIL args '$args' gave $got"; fail=1; fi
done

exit $fail
