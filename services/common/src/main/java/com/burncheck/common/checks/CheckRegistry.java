package com.burncheck.common.checks;

import com.burncheck.common.domain.Severity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every check BurnCheck runs, versioned. Bump {@link #VERSION} when a check is added, removed, or
 * changes what it flags, so stored reports say which rules produced them.
 *
 * <p>Check implementations live in services/scanner and refer to these entries by id.
 */
public final class CheckRegistry {

  /**
   * 1: prompt 9a (root-mfa, cloudtrail-off, ec2-running). 2: prompt 9b (root-mfa severity per
   * DECISIONS #51, 22 more checks, planned new-region-resources).
   */
  public static final int VERSION = 3;

  /** Student-role actions the scan engine itself uses, outside any check. */
  public static final Set<String> ENGINE_ACTIONS = Set.of("ec2:DescribeRegions");

  /**
   * HIGH by default: AWS reports only that root has no MFA, not whether root has a password
   * (DECISIONS #51). CRITICAL when root access keys exist, so root credentials provably exist.
   */
  public static final CheckDefinition ROOT_MFA =
      new CheckDefinition(
          "root-mfa",
          "Root user MFA not confirmed",
          CheckCategory.SECURITY,
          Severity.HIGH,
          Set.of(Severity.HIGH, Severity.CRITICAL),
          CheckStatus.ACTIVE,
          Set.of("iam:GetAccountSummary"),
          new FixSteps(
              List.of(
                  "Verify first: AWS reports no MFA on the root user. If this account was created"
                      + " inside an AWS Organization and nobody ever set a root password, root"
                      + " cannot sign in. Check with the account owner or the management account's"
                      + " IAM › Root access management. Otherwise add MFA now.",
                  "Sign in to the AWS console as the root user (your account email).",
                  "Open the account menu (top right) › Security credentials.",
                  "Under Multi-factor authentication (MFA), choose Assign MFA device.",
                  "Pick an authenticator app or a passkey and follow the steps."),
              List.of()),
          "https://docs.aws.amazon.com/IAM/latest/UserGuide/enable-virt-mfa-for-root.html");

  public static final CheckDefinition ROOT_ACCESS_KEYS =
      new CheckDefinition(
          "root-access-keys",
          "Root user has access keys",
          CheckCategory.SECURITY,
          Severity.CRITICAL,
          Set.of("iam:GetAccountSummary"),
          new FixSteps(
              List.of(
                  "Sign in to the AWS console as the root user (your account email).",
                  "Open the account menu (top right) › Security credentials.",
                  "Under Access keys, deactivate each key, check nothing breaks, then delete it.",
                  "Use an IAM user or IAM Identity Center for programmatic access instead."),
              List.of()),
          "https://docs.aws.amazon.com/IAM/latest/UserGuide/id_root-user_manage_delete-key.html");

  public static final CheckDefinition IAM_USER_MFA =
      new CheckDefinition(
          "iam-user-mfa",
          "IAM user MFA not confirmed",
          CheckCategory.SECURITY,
          Severity.MEDIUM,
          Set.of("iam:ListUsers", "iam:ListMFADevices"),
          new FixSteps(
              List.of(
                  "Verify first: user <name> has no MFA device. A user with only access keys and no console password cannot sign in to the console, so MFA matters less for it. Check IAM › Users › <name> › Security credentials › Console sign-in.",
                  "If the user signs in to the console, choose Assign MFA device in the same tab and follow the steps.",
                  "If nobody uses this user any more, delete it."),
              List.of()),
          "https://docs.aws.amazon.com/IAM/latest/UserGuide/id_credentials_mfa_enable_virtual.html");

  public static final CheckDefinition ACCESS_KEY_OLD =
      new CheckDefinition(
          "access-key-old",
          "Access key older than 90 days",
          CheckCategory.SECURITY,
          Severity.MEDIUM,
          Set.of("iam:ListUsers", "iam:ListAccessKeys"),
          new FixSteps(
              List.of(
                  "Open IAM › Users › <name> › Security credentials.",
                  "Create a new access key and update every place that uses the old one (ending <key-last4>).",
                  "Deactivate the old key, check nothing breaks, then delete it."),
              List.of()),
          "https://docs.aws.amazon.com/IAM/latest/UserGuide/id_credentials_access-keys.html#rotating_access_keys_console");

  public static final CheckDefinition KEY_QUARANTINE_POLICY =
      new CheckDefinition(
          "key-quarantine-policy",
          "AWS quarantined a leaked access key",
          CheckCategory.SECURITY,
          Severity.CRITICAL,
          Set.of("iam:ListUsers", "iam:ListAttachedUserPolicies"),
          new FixSteps(
              List.of(
                  "AWS attached <policy-name> to user <name> because one of its access keys was found in public, for example on GitHub.",
                  "Open IAM › Users › <name> › Security credentials and delete the exposed access key.",
                  "Remove the key from the code or repository where it leaked, and rotate any other secret stored with it.",
                  "Check Billing and every region for resources you did not create, then follow the steps in the AWS support case or email.",
                  "Detach the quarantine policy only after all of the above."),
              List.of()),
          "https://docs.aws.amazon.com/IAM/latest/UserGuide/security-iam-quarantine-policy.html");

  public static final CheckDefinition PORTS_OPEN =
      new CheckDefinition(
          "ports-open",
          "SSH or RDP open to the internet",
          CheckCategory.SECURITY,
          Severity.HIGH,
          Set.of("ec2:DescribeSecurityGroups", "ec2:DescribeInstances"),
          new FixSteps(
              List.of(
                  "Open EC2 › Security Groups in region <region> and select <group-id>.",
                  "Edit inbound rules: change the source of the port 22 or 3389 rule from anywhere (0.0.0.0/0 or ::/0) to My IP, or delete the rule.",
                  "To connect without opening ports at all, use EC2 Instance Connect Endpoint or Session Manager."),
              List.of(
                  "aws ec2 revoke-security-group-ingress --region <region> --group-id <group-id> --protocol tcp --port <port> --cidr 0.0.0.0/0")),
          "https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/security-group-rules.html");

  public static final CheckDefinition S3_PUBLIC =
      new CheckDefinition(
          "s3-public",
          "S3 bucket is public",
          CheckCategory.SECURITY,
          Severity.HIGH,
          Set.of(
              "s3:ListAllMyBuckets",
              "s3:GetBucketPolicyStatus",
              "s3:GetBucketPublicAccessBlock",
              "s3:GetAccountPublicAccessBlock"),
          new FixSteps(
              List.of(
                  "Open S3 › Buckets › <name> › Permissions.",
                  "If the bucket does not need to be public, edit Block public access and turn on Block all public access.",
                  "If it does (for example a static website), make sure the bucket policy only allows s3:GetObject on the files meant to be public.",
                  "To protect every bucket at once, turn on Block Public Access in S3 › Block Public Access settings for this account."),
              List.of(
                  "aws s3api put-public-access-block --bucket <name> --public-access-block-configuration BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true")),
          "https://docs.aws.amazon.com/AmazonS3/latest/userguide/access-control-block-public-access.html");

  public static final CheckDefinition CLOUDTRAIL_OFF =
      new CheckDefinition(
          "cloudtrail-off",
          "CloudTrail is not recording",
          CheckCategory.SECURITY,
          Severity.HIGH,
          Set.of("cloudtrail:DescribeTrails", "cloudtrail:GetTrailStatus"),
          new FixSteps(
              List.of(
                  "Open CloudTrail › Trails.",
                  "If a trail exists but is stopped, open it and choose Start logging.",
                  "Otherwise choose Create trail, keep \"multi-Region\" on, and create it."),
              List.of()),
          "https://docs.aws.amazon.com/awscloudtrail/latest/userguide/cloudtrail-create-a-trail-using-the-console-first-time.html");

  public static final CheckDefinition BUDGET_MISSING =
      new CheckDefinition(
          "budget-missing",
          "No AWS Budget",
          CheckCategory.BILLING_SETUP,
          Severity.MEDIUM,
          Set.of("budgets:ViewBudget"),
          new FixSteps(
              List.of(
                  "Open Billing and Cost Management › Budgets › Create budget.",
                  "Choose the Monthly cost budget template, set an amount you are comfortable with, and add your email.",
                  "AWS emails you when actual or forecast spend crosses the alerts."),
              List.of()),
          "https://docs.aws.amazon.com/cost-management/latest/userguide/budgets-create.html");

  public static final CheckDefinition BILLING_ALARM_MISSING =
      new CheckDefinition(
          "billing-alarm-missing",
          "No billing alarm in us-east-1",
          CheckCategory.BILLING_SETUP,
          Severity.MEDIUM,
          Set.of("cloudwatch:DescribeAlarms"),
          new FixSteps(
              List.of(
                  "Open Billing and Cost Management › Billing preferences and turn on Receive CloudWatch billing alerts.",
                  "Switch the console to US East (N. Virginia), us-east-1: AWS publishes billing metrics only there.",
                  "Open CloudWatch › Alarms › Create alarm, choose Billing › Total Estimated Charge, and set a threshold with an email notification."),
              List.of()),
          "https://docs.aws.amazon.com/AmazonCloudWatch/latest/monitoring/monitor_estimated_charges_with_cloudwatch.html");

  public static final CheckDefinition CREDITS_RUNWAY =
      new CheckDefinition(
          "credits-runway",
          "Free plan runs out soon",
          CheckCategory.BILLING_SETUP,
          Severity.MEDIUM,
          Set.of(Severity.MEDIUM, Severity.HIGH),
          CheckStatus.ACTIVE,
          Set.of("freetier:GetAccountPlanState"),
          new FixSteps(
              List.of(
                  "At your current burn, your AWS Free plan runs out on <projected-run-out-on>: it ends on <expires-at>, or earlier when its credits are used up.",
                  "Stop or delete the biggest costs on this report first; every one you remove pushes that date back.",
                  "When it ends, AWS closes the account unless you upgrade to a paid plan, and resources are deleted after the grace period.",
                  "Back up anything you need, delete what you no longer use, and decide before that date whether to upgrade (Billing and Cost Management › Free Tier)."),
              List.of()),
          "https://docs.aws.amazon.com/awsaccountbilling/latest/aboutv2/free-tier-plans.html");

  public static final CheckDefinition EC2_RUNNING =
      new CheckDefinition(
          "ec2-running",
          "EC2 instance is running",
          CheckCategory.CREDIT_BURNER,
          Severity.MEDIUM,
          Set.of("ec2:DescribeInstances"),
          new FixSteps(
              List.of(
                  "Open EC2 › Instances in region <region>.",
                  "Select instance <instance-id>.",
                  "Choose Instance state › Stop instance, or Terminate instance if you no longer"
                      + " need it (terminating deletes its root volume)."),
              List.of("aws ec2 stop-instances --region <region> --instance-ids <instance-id>")),
          "https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/Stop_Start.html");

  public static final CheckDefinition NAT_GATEWAY =
      new CheckDefinition(
          "nat-gateway",
          "NAT gateway is running",
          CheckCategory.CREDIT_BURNER,
          Severity.HIGH,
          Set.of("ec2:DescribeNatGateways"),
          new FixSteps(
              List.of(
                  "NAT gateways bill every hour they exist, plus data processed, even with no traffic.",
                  "Open VPC › NAT gateways in region <region> and select <nat-gateway-id>.",
                  "If nothing in a private subnet needs internet access, choose Actions › Delete NAT gateway, then release its Elastic IP."),
              List.of(
                  "aws ec2 delete-nat-gateway --region <region> --nat-gateway-id <nat-gateway-id>")),
          "https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateway-working-with.html");

  public static final CheckDefinition PUBLIC_IP_IDLE =
      new CheckDefinition(
          "public-ip-idle",
          "Elastic IP not attached to anything",
          CheckCategory.CREDIT_BURNER,
          Severity.LOW,
          Set.of("ec2:DescribeAddresses"),
          new FixSteps(
              List.of(
                  "Every public IPv4 address is billed by the hour, attached or not.",
                  "Open EC2 › Elastic IPs in region <region> and select <public-ip>.",
                  "If you do not need it, choose Actions › Release Elastic IP address."),
              List.of("aws ec2 release-address --region <region> --allocation-id <allocation-id>")),
          "https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/working-with-eips.html");

  public static final CheckDefinition LOAD_BALANCER =
      new CheckDefinition(
          "load-balancer",
          "Load balancer is running",
          CheckCategory.CREDIT_BURNER,
          Severity.MEDIUM,
          Set.of("elasticloadbalancing:DescribeLoadBalancers"),
          new FixSteps(
              List.of(
                  "Load balancers bill every hour they exist, even with no targets.",
                  "Open EC2 › Load Balancers in region <region> and select <name>.",
                  "If nothing uses it, choose Actions › Delete load balancer."),
              List.of()),
          "https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-delete.html");

  public static final CheckDefinition EBS_UNATTACHED =
      new CheckDefinition(
          "ebs-unattached",
          "EBS volume not attached",
          CheckCategory.CREDIT_BURNER,
          Severity.LOW,
          Set.of("ec2:DescribeVolumes"),
          new FixSteps(
              List.of(
                  "Unattached volumes keep billing for their storage.",
                  "Open EC2 › Volumes in region <region> and select <volume-id>.",
                  "If you need the data, create a snapshot first. Then choose Actions › Delete volume."),
              List.of("aws ec2 delete-volume --region <region> --volume-id <volume-id>")),
          "https://docs.aws.amazon.com/ebs/latest/userguide/ebs-deleting-volume.html");

  public static final CheckDefinition SNAPSHOT_OLD =
      new CheckDefinition(
          "snapshot-old",
          "EBS snapshot older than 90 days",
          CheckCategory.CREDIT_BURNER,
          Severity.LOW,
          Set.of("ec2:DescribeSnapshots"),
          new FixSteps(
              List.of(
                  "Open EC2 › Snapshots in region <region> and select <snapshot-id>.",
                  "If no AMI or backup plan still needs it, choose Actions › Delete snapshot."),
              List.of("aws ec2 delete-snapshot --region <region> --snapshot-id <snapshot-id>")),
          "https://docs.aws.amazon.com/ebs/latest/userguide/ebs-deleting-snapshot.html");

  public static final CheckDefinition RDS_INSTANCE =
      new CheckDefinition(
          "rds-instance",
          "RDS database exists",
          CheckCategory.CREDIT_BURNER,
          Severity.MEDIUM,
          Set.of("rds:DescribeDBInstances"),
          new FixSteps(
              List.of(
                  "A running database bills every hour; a stopped one still bills for storage, and AWS starts it again after 7 days.",
                  "Open RDS › Databases in region <region> and select <name>.",
                  "If you no longer need it, choose Actions › Delete. Take a final snapshot if you may need the data."),
              List.of()),
          "https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_DeleteInstance.html");

  public static final CheckDefinition EKS_CLUSTER =
      new CheckDefinition(
          "eks-cluster",
          "EKS cluster exists",
          CheckCategory.CREDIT_BURNER,
          Severity.HIGH,
          Set.of("eks:ListClusters"),
          new FixSteps(
              List.of(
                  "Every EKS cluster bills a control-plane fee each hour, plus its nodes.",
                  "Open EKS › Clusters in region <region> and select <name>.",
                  "Delete its node groups and Fargate profiles, then choose Delete cluster."),
              List.of()),
          "https://docs.aws.amazon.com/eks/latest/userguide/delete-cluster.html");

  public static final CheckDefinition SAGEMAKER_ENDPOINT =
      new CheckDefinition(
          "sagemaker-endpoint",
          "SageMaker endpoint is in service",
          CheckCategory.CREDIT_BURNER,
          Severity.HIGH,
          Set.of("sagemaker:ListEndpoints", "sagemaker:DescribeEndpoint"),
          new FixSteps(
              List.of(
                  "Real-time endpoints bill for their instances every hour, even with no requests.",
                  "Open SageMaker AI › Inference › Endpoints in region <region> and select <name>.",
                  "If you are done testing, choose Delete."),
              List.of("aws sagemaker delete-endpoint --region <region> --endpoint-name <name>")),
          "https://docs.aws.amazon.com/sagemaker/latest/dg/realtime-endpoints-delete-resources.html");

  public static final CheckDefinition SAGEMAKER_NOTEBOOK =
      new CheckDefinition(
          "sagemaker-notebook",
          "SageMaker notebook is running",
          CheckCategory.CREDIT_BURNER,
          Severity.MEDIUM,
          Set.of("sagemaker:ListNotebookInstances"),
          new FixSteps(
              List.of(
                  "Notebook instances bill every hour they are InService.",
                  "Open SageMaker AI › Notebooks in region <region> and select <name>.",
                  "Choose Stop when you are not using it, or Delete if you are done."),
              List.of(
                  "aws sagemaker stop-notebook-instance --region <region> --notebook-instance-name <name>")),
          "https://docs.aws.amazon.com/sagemaker/latest/dg/nbi.html");

  public static final CheckDefinition OPENSEARCH_DOMAIN =
      new CheckDefinition(
          "opensearch-domain",
          "OpenSearch domain exists",
          CheckCategory.CREDIT_BURNER,
          Severity.HIGH,
          Set.of("es:ListDomainNames"),
          new FixSteps(
              List.of(
                  "OpenSearch domains bill for their instances and storage every hour.",
                  "Open Amazon OpenSearch Service › Domains in region <region> and select <name>.",
                  "If you no longer need it, choose Actions › Delete."),
              List.of()),
          "https://docs.aws.amazon.com/opensearch-service/latest/developerguide/gsgdeleting.html");

  public static final CheckDefinition OPENSEARCH_SERVERLESS =
      new CheckDefinition(
          "opensearch-serverless",
          "OpenSearch Serverless collection is active",
          CheckCategory.CREDIT_BURNER,
          Severity.HIGH,
          Set.of("aoss:ListCollections"),
          new FixSteps(
              List.of(
                  "Serverless collections bill a minimum number of compute units every hour, even when idle.",
                  "Open Amazon OpenSearch Service › Serverless › Collections in region <region> and select <name>.",
                  "If you are done, choose Delete."),
              List.of()),
          "https://docs.aws.amazon.com/opensearch-service/latest/developerguide/serverless-manage.html");

  public static final CheckDefinition ELASTICACHE_CLUSTER =
      new CheckDefinition(
          "elasticache-cluster",
          "ElastiCache cluster is running",
          CheckCategory.CREDIT_BURNER,
          Severity.MEDIUM,
          Set.of("elasticache:DescribeCacheClusters"),
          new FixSteps(
              List.of(
                  "ElastiCache nodes bill every hour.",
                  "Open ElastiCache in region <region> and find <name>.",
                  "If you no longer need it, delete the cluster (take a backup first if you may need the data)."),
              List.of()),
          "https://docs.aws.amazon.com/AmazonElastiCache/latest/dg/Clusters.Delete.html");

  public static final CheckDefinition LOG_GROUP_NO_EXPIRY =
      new CheckDefinition(
          "log-group-no-expiry",
          "Log groups never expire",
          CheckCategory.CREDIT_BURNER,
          Severity.LOW,
          Set.of("logs:DescribeLogGroups"),
          new FixSteps(
              List.of(
                  "<count> log groups in region <region> keep their logs forever, and stored logs bill every month.",
                  "Open CloudWatch › Log groups in region <region>.",
                  "For each group, choose Actions › Edit retention setting and pick a period such as 30 days."),
              List.of()),
          "https://docs.aws.amazon.com/AmazonCloudWatch/latest/logs/Working-with-log-groups-and-streams.html#SettingLogRetention");

  /**
   * Planned for prompt 12: "never used" needs the account's scan history, which is persisted from
   * then. Registered now so SPEC's 26 checks and their permissions are all accounted for.
   */
  public static final CheckDefinition NEW_REGION_RESOURCES =
      new CheckDefinition(
          "new-region-resources",
          "Resources in a region this account has never used",
          CheckCategory.ANOMALY,
          Severity.HIGH,
          Set.of(Severity.HIGH),
          CheckStatus.PLANNED,
          Set.of("tag:GetResources"),
          new FixSteps(
              List.of(
                  "Open the console in region <region> and check each listed resource.",
                  "If you did not create it, treat the account as compromised: rotate every access"
                      + " key and check IAM for users or roles you do not recognise.",
                  "Delete the resources you do not need."),
              List.of()),
          "https://docs.aws.amazon.com/IAM/latest/UserGuide/id_credentials_access-keys.html");

  /** Every registered check, active and planned, in SPEC order. */
  public static final List<CheckDefinition> ALL =
      List.of(
          // Security
          ROOT_MFA,
          ROOT_ACCESS_KEYS,
          IAM_USER_MFA,
          ACCESS_KEY_OLD,
          KEY_QUARANTINE_POLICY,
          PORTS_OPEN,
          S3_PUBLIC,
          CLOUDTRAIL_OFF,
          // Billing setup
          BUDGET_MISSING,
          BILLING_ALARM_MISSING,
          CREDITS_RUNWAY,
          // Credit burners
          EC2_RUNNING,
          NAT_GATEWAY,
          PUBLIC_IP_IDLE,
          LOAD_BALANCER,
          EBS_UNATTACHED,
          SNAPSHOT_OLD,
          RDS_INSTANCE,
          EKS_CLUSTER,
          SAGEMAKER_ENDPOINT,
          SAGEMAKER_NOTEBOOK,
          OPENSEARCH_DOMAIN,
          OPENSEARCH_SERVERLESS,
          ELASTICACHE_CLUSTER,
          LOG_GROUP_NO_EXPIRY,
          // Anomaly
          NEW_REGION_RESOURCES);

  /** The checks the engine runs, in registry order. */
  public static final List<CheckDefinition> ACTIVE =
      ALL.stream().filter(CheckDefinition::active).toList();

  // ---- Coverage notes: what checks knowingly do not look at (DECISIONS #57)

  public static final CoverageNote S3_ACL_NOT_CHECKED =
      new CoverageNote(
          "s3-acl-not-checked",
          S3_PUBLIC.id(),
          "Public access granted only through bucket ACLs is not checked (that needs"
              + " s3:GetBucketAcl). New buckets have ACLs off by default.");

  public static final CoverageNote ELASTICACHE_SERVERLESS_NOT_CHECKED =
      new CoverageNote(
          "elasticache-serverless-not-checked",
          ELASTICACHE_CLUSTER.id(),
          "ElastiCache Serverless caches are not listed; only node-based clusters are.");

  public static final CoverageNote EKS_OPENSEARCH_COUNT_ONLY =
      new CoverageNote(
          "eks-opensearch-count-only",
          EKS_CLUSTER.id(),
          "EKS clusters and OpenSearch domains are found and counted, but not inspected (size,"
              + " node count).");

  /** Attached only when the account is not on the Free plan, or its plan could not be read. */
  public static final CoverageNote PROMO_CREDITS_NOT_CHECKED =
      new CoverageNote(
          "promo-credits-not-checked",
          CREDITS_RUNWAY.id(),
          "Promotional credits on paid-plan accounts are not read from AWS.");

  /** Every coverage note, in the order scan results list them. */
  /**
   * Added only when a resource that costs money has no list price yet (a new instance type or
   * region, or the weekly price table not yet filled), so the burn and the runway leave it out.
   */
  public static final CoverageNote PRICE_UNAVAILABLE =
      new CoverageNote(
          "price-unavailable",
          CREDITS_RUNWAY.id(),
          "Some resources have no list price yet, so their cost is not in the monthly burn or the runway.");

  public static final List<CoverageNote> NOT_CHECKED =
      List.of(
          S3_ACL_NOT_CHECKED,
          ELASTICACHE_SERVERLESS_NOT_CHECKED,
          EKS_OPENSEARCH_COUNT_ONLY,
          PROMO_CREDITS_NOT_CHECKED,
          PRICE_UNAVAILABLE);

  private static final Map<String, CheckDefinition> BY_ID =
      ALL.stream().collect(Collectors.toUnmodifiableMap(CheckDefinition::id, Function.identity()));

  private CheckRegistry() {}

  public static Optional<CheckDefinition> byId(String id) {
    return Optional.ofNullable(BY_ID.get(id));
  }

  /** Every student-role action BurnCheck uses: the engine's plus each check's, planned included. */
  public static Set<String> allActions() {
    return Stream.concat(
            ENGINE_ACTIONS.stream(), ALL.stream().flatMap(c -> c.requiredActions().stream()))
        .collect(Collectors.toUnmodifiableSet());
  }
}
