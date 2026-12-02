# Student read-only role template

`burncheck-readonly.yaml` is the only thing BurnCheck asks a student to create in their AWS account. It creates one IAM role and nothing else.

| Part | What it is |
|---|---|
| Role name | `BurnCheckReadOnly-<LinkSuffix>` (one per link, so the same account can be linked twice) |
| Permissions | The read-only actions listed in SPEC "Security design baseline". No wildcards, no writes, no S3 object or database reads. |
| Trust policy | One principal: the exact BurnCheck scanner role ARN. It must also present this link's `ExternalId`. |
| Revoking | Delete the stack. Access ends at once. |

The scanner role is different per stage. On dev it is `arn:aws:iam::<dev-account-id>:role/burncheck-dev-scanner` (DECISIONS #32).

## Changing the permissions

Do not edit the action list on its own. The template, the SPEC list and the web copy change together (CLAUDE.md security rule 1):

1. Change the list in `docs/SPEC.md` ("Read-only policy actions").
2. Change `templates/burncheck-readonly.yaml` to match.
3. Add the plain-English explanation in `apps/web/content/permissions.json`.
4. Run `pnpm --dir apps/web gen:policy` and commit the regenerated JSON.

Two tests enforce this:
- `ReadOnlyRoleTemplateTest` in `services/common` fails if the template and SPEC differ in either direction, if any action has a wildcard or is not a `List`, `Describe`, `Get` or `View` action, if the template creates anything besides the role, or if the trust policy is anything other than the scanner role plus the ExternalId.
- `apps/web/lib/policy.test.ts` fails if the generated JSON or the explanations are out of step with the template.

## IAM Access Analyzer validation

Run this before any change to the template is merged, and again before launch (SPEC "Pre-launch checklist" needs zero security warnings). `validate-policy` only reads the document you send; it changes nothing in the account.

```bash
# 1. Extract the two policies from the template.
pnpm --dir apps/web gen:policy
node -e '
  const g = require("./apps/web/lib/generated/readonly-policy.json");
  const fs = require("fs");
  fs.writeFileSync("/tmp/bc-identity.json", JSON.stringify(g.policyDocument));
  fs.writeFileSync("/tmp/bc-trust.json", JSON.stringify({
    Version: "2012-10-17",
    Statement: [{
      Effect: "Allow",
      Principal: { AWS: "arn:aws:iam::<dev-account-id>:role/burncheck-dev-scanner" },
      Action: "sts:AssumeRole",
      Condition: { StringEquals: { "sts:ExternalId": "x".repeat(40) } },
    }],
  }));'

# 2. The permissions policy.
aws accessanalyzer validate-policy --profile burncheck-dev --region ap-south-1 \
  --policy-type IDENTITY_POLICY --policy-document file:///tmp/bc-identity.json

# 3. The trust policy.
aws accessanalyzer validate-policy --profile burncheck-dev --region ap-south-1 \
  --policy-type RESOURCE_POLICY \
  --validate-policy-resource-type AWS::IAM::AssumeRolePolicyDocument \
  --policy-document file:///tmp/bc-trust.json
```

Each prints a `findings` list. It must be empty. Any `SECURITY_WARNING` or `ERROR` blocks the change. A `SUGGESTION` or `WARNING` needs a written reason in the PR if it is left in place.

To check the template itself: `aws cloudformation validate-template --template-body file://templates/burncheck-readonly.yaml`.

Last run: 2026-11-14, zero findings on both policies.

## The dev test link

One real copy of the role exists for testing the scanner (prompt 9 onwards).

| | |
|---|---|
| Account | `burncheck-test-student` (never `burncheck-dev`) |
| Stack | `BurnCheckReadOnly`, in `ap-south-1` |
| Role | `BurnCheckReadOnly-dev-test-student` |
| Trusts | the dev scanner role, with the ExternalId |
| Email parameter | `dev-test@burncheck.invalid` (a placeholder; no real user owns this link) |
| ExternalId | in `.local/test-student-link.env` on the owner's machine. Git-ignored, never committed. |
| How the scanner gets it | `scripts/dev/seed-test-link.sh` writes it to the link's item in `burncheck-dev-links`, the same place a real link keeps it, without printing it. The scanner reads it there per scan (DECISIONS #46). |

Create it through a change set so it can be reviewed first:

```bash
source .local/test-student-link.env   # sets EXTERNAL_ID
SCANNER_ARN=$(aws iam get-role --profile burncheck-dev --role-name burncheck-dev-scanner \
  --query Role.Arn --output text)

aws cloudformation create-change-set --profile burncheck-test-student --region ap-south-1 \
  --stack-name BurnCheckReadOnly --change-set-name initial --change-set-type CREATE \
  --template-body file://templates/burncheck-readonly.yaml \
  --capabilities CAPABILITY_NAMED_IAM \
  --parameters \
    ParameterKey=BurnCheckUserEmail,ParameterValue=dev-test@burncheck.invalid \
    ParameterKey=ExternalId,ParameterValue="$EXTERNAL_ID" \
    ParameterKey=LinkSuffix,ParameterValue=dev-test-student \
    ParameterKey=BurnCheckScannerRoleArn,ParameterValue="$SCANNER_ARN"

aws cloudformation describe-change-set --profile burncheck-test-student --region ap-south-1 \
  --stack-name BurnCheckReadOnly --change-set-name initial     # review: one AWS::IAM::Role, Add
aws cloudformation execute-change-set --profile burncheck-test-student --region ap-south-1 \
  --stack-name BurnCheckReadOnly --change-set-name initial
```

Remove it (this is also how a student revokes access):

```bash
aws cloudformation delete-stack --profile burncheck-test-student --region ap-south-1 \
  --stack-name BurnCheckReadOnly
```

## Not in the template yet

Both arrive in prompt 11, with the API endpoints they depend on (DECISIONS #41):
- The auto-connect callback (`POST /links/callback`), so the stack can tell BurnCheck it was created.
- Hosting the template in a versioned S3 bucket for the quick-create link.
