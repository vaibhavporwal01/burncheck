#!/usr/bin/env bash
# Seeds the dev test link into burncheck-dev-links, so the deployed scanner can scan the
# burncheck-test-student account the same way it scans a real student's (DECISIONS #46).
#
#   scripts/dev/seed-test-link.sh                       # the real link (ExternalId from .local)
#   scripts/dev/seed-test-link.sh --wrong-external-id   # negative control: a random ExternalId
#
# The ExternalId is read from .local/test-student-link.env (git-ignored) and is never printed,
# never passed on a command line, and never committed. It goes to DynamoDB through a mode-600
# temp file under .local/ that is deleted on exit. Prints only the new linkId.
#
# Needs the burncheck-dev and burncheck-test-student AWS profiles, jq and openssl.
set -euo pipefail
set +x   # never trace: a trace would print the secret
case $- in *x*) echo "refusing to run with xtrace on" >&2; exit 1 ;; esac

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
ENV_FILE="$ROOT/.local/test-student-link.env"
REGION=ap-south-1
DEV_PROFILE=burncheck-dev
STUDENT_PROFILE=burncheck-test-student
TABLE=burncheck-dev-links
UID_VALUE=dev-test-student   # fixed test user; AssumeRole session name is burncheck-dev-test-student

mode=real
case "${1:-}" in
  "") ;;
  --wrong-external-id) mode=wrong ;;
  *) echo "usage: $0 [--wrong-external-id]" >&2; exit 2 ;;
esac

[ -f "$ENV_FILE" ] || { echo "missing $ENV_FILE" >&2; exit 1; }
# Loads EXTERNAL_ID and LINK_SUFFIX as plain shell variables (not exported).
# shellcheck disable=SC1090
. "$ENV_FILE"
: "${EXTERNAL_ID:?EXTERNAL_ID not set in $ENV_FILE}"
: "${LINK_SUFFIX:?LINK_SUFFIX not set in $ENV_FILE}"

if [ "$mode" = wrong ]; then
  # 48 random hex characters: valid for the template, but not the role's ExternalId.
  EXTERNAL_ID=$(openssl rand -hex 24)
fi

ACCOUNT_ID=$(aws sts get-caller-identity --profile "$STUDENT_PROFILE" --query Account --output text)
LINK_ID=$(uuidgen | tr '[:upper:]' '[:lower:]')

umask 077
ITEM_FILE=$(mktemp "$ROOT/.local/link-item.XXXXXX")
trap 'rm -f "$ITEM_FILE"' EXIT

# The secret reaches jq through its environment only, never argv.
BC_EXTERNAL_ID="$EXTERNAL_ID" jq -n \
  --arg uid "$UID_VALUE" \
  --arg linkId "$LINK_ID" \
  --arg accountId "$ACCOUNT_ID" \
  --arg roleArn "arn:aws:iam::$ACCOUNT_ID:role/BurnCheckReadOnly-$LINK_SUFFIX" \
  --arg createdAt "$(date -u +%Y-%m-%dT%H:%M:%SZ)" \
  --arg note "$mode" \
  '{
     uid: {S: $uid},
     linkId: {S: $linkId},
     accountId: {S: $accountId},
     roleArn: {S: $roleArn},
     externalId: {S: env.BC_EXTERNAL_ID},
     status: {S: "CONNECTED"},
     version: {N: "1"},
     createdAt: {S: $createdAt},
     devNote: {S: ("dev test link (" + $note + ")")}
   }' > "$ITEM_FILE"
unset EXTERNAL_ID

aws dynamodb put-item --profile "$DEV_PROFILE" --region "$REGION" \
  --table-name "$TABLE" \
  --item "file://$ITEM_FILE" \
  --condition-expression "attribute_not_exists(uid)"

echo "$LINK_ID"
echo "Seeded $mode link $LINK_ID for uid $UID_VALUE. Next: scripts/dev/enqueue-test-scan.sh $LINK_ID" >&2
