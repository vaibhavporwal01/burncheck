const SCANNER_ROLE_ARN = /^arn:aws:iam::\d{12}:role\/[A-Za-z0-9+=,.@_-]+$/;

/**
 * Trust policy for the manual IAM setup. Same shape as the CloudFormation template's
 * AssumeRolePolicyDocument: only the exact BurnCheck scanner role, only with this link's
 * ExternalId (SPEC "Security baseline"). Never the whole BurnCheck account.
 */
export function buildTrustPolicy(scannerRoleArn: string, externalId: string) {
  if (!SCANNER_ROLE_ARN.test(scannerRoleArn)) throw new Error("Invalid scanner role ARN");
  if (externalId.length < 32) throw new Error("ExternalId too short");
  return {
    Version: "2012-10-17",
    Statement: [
      {
        Effect: "Allow",
        Principal: { AWS: scannerRoleArn },
        Action: "sts:AssumeRole",
        Condition: { StringEquals: { "sts:ExternalId": externalId } },
      },
    ],
  };
}
