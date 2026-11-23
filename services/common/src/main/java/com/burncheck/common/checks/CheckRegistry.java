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

  public static final int VERSION = 1;

  /** Student-role actions the scan engine itself uses, outside any check. */
  public static final Set<String> ENGINE_ACTIONS = Set.of("ec2:DescribeRegions");

  public static final CheckDefinition ROOT_MFA =
      new CheckDefinition(
          "root-mfa",
          "Root user has no MFA",
          CheckCategory.SECURITY,
          Severity.CRITICAL,
          Set.of("iam:GetAccountSummary"),
          new FixSteps(
              List.of(
                  "Sign in to the AWS console as the root user (your account email).",
                  "Open the account menu (top right) › Security credentials.",
                  "Under Multi-factor authentication (MFA), choose Assign MFA device.",
                  "Pick an authenticator app or a passkey and follow the steps."),
              List.of()),
          "https://docs.aws.amazon.com/IAM/latest/UserGuide/enable-virt-mfa-for-root.html");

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
              List.of("aws cloudtrail start-logging --name <trail-name> --region <region>")),
          "https://docs.aws.amazon.com/awscloudtrail/latest/userguide/cloudtrail-create-a-trail-using-the-console-first-time.html");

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

  public static final List<CheckDefinition> ALL = List.of(ROOT_MFA, CLOUDTRAIL_OFF, EC2_RUNNING);

  private static final Map<String, CheckDefinition> BY_ID =
      ALL.stream().collect(Collectors.toUnmodifiableMap(CheckDefinition::id, Function.identity()));

  private CheckRegistry() {}

  public static Optional<CheckDefinition> byId(String id) {
    return Optional.ofNullable(BY_ID.get(id));
  }

  /** Every student-role action BurnCheck uses: the engine's plus each check's. */
  public static Set<String> allActions() {
    return Stream.concat(
            ENGINE_ACTIONS.stream(), ALL.stream().flatMap(c -> c.requiredActions().stream()))
        .collect(Collectors.toUnmodifiableSet());
  }
}
