#!/usr/bin/env bash
# Queues one scan of a seeded dev test link, the way the API will (prompt 12): a QUEUED item in
# burncheck-dev-scans, then {uid, linkId, scanId} on the burncheck-dev-scan queue.
#
#   scripts/dev/enqueue-test-scan.sh <linkId>
#
# Prints only the new scanId. Then: scripts/dev/show-test-scan.sh <scanId>
set -euo pipefail

REGION=ap-south-1
PROFILE=burncheck-dev
UID_VALUE=dev-test-student

LINK_ID=${1:?usage: $0 <linkId>}
[[ $LINK_ID =~ ^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$ ]] \
  || { echo "linkId must be a lowercase UUID" >&2; exit 2; }

SCAN_ID=$(uuidgen | tr '[:upper:]' '[:lower:]')
EXPIRES_AT=$(( $(date -u +%s) + 30 * 24 * 3600 ))

ITEM=$(jq -nc \
  --arg uid "$UID_VALUE" --arg scanId "$SCAN_ID" --arg linkId "$LINK_ID" \
  --arg requestedAt "$(date -u +%Y-%m-%dT%H:%M:%SZ)" --arg expiresAt "$EXPIRES_AT" \
  '{uid: {S: $uid}, scanId: {S: $scanId}, linkId: {S: $linkId},
    linkSort: {S: ($linkId + "#" + $scanId)}, status: {S: "QUEUED"},
    requestedAt: {S: $requestedAt}, expiresAt: {N: $expiresAt}}')
aws dynamodb put-item --profile "$PROFILE" --region "$REGION" \
  --table-name burncheck-dev-scans --item "$ITEM" \
  --condition-expression "attribute_not_exists(uid)"

QUEUE_URL=$(aws sqs get-queue-url --profile "$PROFILE" --region "$REGION" \
  --queue-name burncheck-dev-scan --query QueueUrl --output text)
BODY=$(jq -nc --arg uid "$UID_VALUE" --arg linkId "$LINK_ID" --arg scanId "$SCAN_ID" \
  '{uid: $uid, linkId: $linkId, scanId: $scanId}')
aws sqs send-message --profile "$PROFILE" --region "$REGION" \
  --queue-url "$QUEUE_URL" --message-body "$BODY" > /dev/null

echo "$SCAN_ID"
echo "Queued scan $SCAN_ID. Check it with: scripts/dev/show-test-scan.sh $SCAN_ID" >&2
