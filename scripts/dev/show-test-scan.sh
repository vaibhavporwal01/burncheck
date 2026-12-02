#!/usr/bin/env bash
# Shows the status and summary of one dev test scan. Prints no ARN, account id or secret: the scan
# item holds none.
#
#   scripts/dev/show-test-scan.sh <scanId>
set -euo pipefail

SCAN_ID=${1:?usage: $0 <scanId>}
KEY=$(jq -nc --arg scanId "$SCAN_ID" '{uid: {S: "dev-test-student"}, scanId: {S: $scanId}}')

aws dynamodb get-item --profile burncheck-dev --region ap-south-1 \
  --table-name burncheck-dev-scans --key "$KEY" --consistent-read \
  --projection-expression "#s, failureReason, startedAt, finishedAt, findingCount, severityCounts, coverageGaps, coverageNotes, checkRegistryVersion, burnLowCents, burnHighCents, burnBasis, runwayOn, runwayDaysLeft" \
  --expression-attribute-names '{"#s": "status"}' \
  --output json | jq '.Item // "no such scan"'
