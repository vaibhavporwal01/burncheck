package com.burncheck.scanner.domain.checks;

import static com.burncheck.scanner.domain.checks.Fixtures.NOW;
import static com.burncheck.scanner.domain.checks.Fixtures.inventory;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.domain.Severity;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.AccessKey;
import com.burncheck.scanner.domain.inventory.AccountPublicAccessBlock;
import com.burncheck.scanner.domain.inventory.AccountSummary;
import com.burncheck.scanner.domain.inventory.Ec2Instance;
import com.burncheck.scanner.domain.inventory.IamUser;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.PublicAccessBlock;
import com.burncheck.scanner.domain.inventory.S3Bucket;
import com.burncheck.scanner.domain.inventory.SecurityGroup;
import com.burncheck.scanner.domain.inventory.SecurityGroup.IngressRule;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SecurityChecksTest {

  private static final PublicAccessBlock ALL_ON = new PublicAccessBlock(true, true, true, true);
  private static final PublicAccessBlock ALL_OFF =
      new PublicAccessBlock(false, false, false, false);

  // ---- root-access-keys

  @Test
  void rootAccessKeysAreCritical() {
    List<Finding> f =
        new RootAccessKeysCheck()
            .evaluate(
                inventory()
                    .add(Kinds.ACCOUNT_SUMMARY, List.of(new AccountSummary(true, true)))
                    .build());
    assertEquals(1, f.size());
    assertEquals(Severity.CRITICAL, f.get(0).severity());
    FixPlaceholders.assertResolvable(f);
    assertTrue(
        new RootAccessKeysCheck()
            .evaluate(
                inventory()
                    .add(Kinds.ACCOUNT_SUMMARY, List.of(new AccountSummary(true, false)))
                    .build())
            .isEmpty());
  }

  // ---- iam-user-mfa

  @Test
  void usersWithoutMfaAreMediumAndNamesStayOutOfEvidence() {
    List<Finding> f =
        new IamUserMfaCheck()
            .evaluate(
                inventory()
                    .add(Kinds.IAM_USERS, List.of(user("alice", true), user("bob", false)))
                    .build());
    assertEquals(1, f.size());
    assertEquals(Severity.MEDIUM, f.get(0).severity());
    assertEquals("arn:aws:iam::111122223333:user/bob", f.get(0).resourceKey());
    assertEquals("bob", f.get(0).displayName().value());
    assertFalse(f.get(0).evidence().containsValue("bob"));
    FixPlaceholders.assertResolvable(f);
  }

  // ---- access-key-old

  @Test
  void onlyActiveKeysOlderThan90DaysAndOnlyTheirLastFour() {
    IamUser user =
        new IamUser(
            "arn:aws:iam::111122223333:user/bob",
            "bob",
            UntrustedText.of("bob"),
            true,
            List.of(
                key("AKIAOLDACTIVE0001", "Active", 91),
                key("AKIAOLDINACTIVE02", "Inactive", 200),
                key("AKIANEWACTIVE0003", "Active", 89)),
            List.of());
    List<Finding> f =
        new AccessKeyOldCheck().evaluate(inventory().add(Kinds.IAM_USERS, List.of(user)).build());
    assertEquals(1, f.size());
    assertEquals("0001", f.get(0).evidence().get("keyLast4"));
    assertEquals("91", f.get(0).evidence().get("ageDays"));
    assertTrue(f.get(0).evidence().values().stream().noneMatch(v -> v.contains("AKIA")));
    FixPlaceholders.assertResolvable(f);
  }

  // ---- key-quarantine-policy

  @Test
  void quarantinePolicyIsCritical() {
    IamUser user =
        new IamUser(
            "arn:aws:iam::111122223333:user/bob",
            "bob",
            UntrustedText.of("bob"),
            true,
            List.of(),
            List.of("ReadOnlyAccess", "AWSCompromisedKeyQuarantineV3"));
    List<Finding> f =
        new KeyQuarantinePolicyCheck()
            .evaluate(inventory().add(Kinds.IAM_USERS, List.of(user)).build());
    assertEquals(1, f.size());
    assertEquals(Severity.CRITICAL, f.get(0).severity());
    assertEquals("AWSCompromisedKeyQuarantineV3", f.get(0).evidence().get("policyName"));
    FixPlaceholders.assertResolvable(f);
  }

  // ---- ports-open

  @Test
  void sshOrRdpFromAnywhereIncludingAllTrafficAndRanges() {
    SecurityGroup ssh = group("sg-ssh", new IngressRule("tcp", 22, 22, List.of("0.0.0.0/0")));
    SecurityGroup range = group("sg-range", new IngressRule("tcp", 3000, 3400, List.of("::/0")));
    SecurityGroup all = group("sg-all", new IngressRule("-1", -1, -1, List.of("0.0.0.0/0")));
    SecurityGroup mine = group("sg-mine", new IngressRule("tcp", 22, 22, List.of("1.2.3.4/32")));
    SecurityGroup web = group("sg-web", new IngressRule("tcp", 443, 443, List.of("0.0.0.0/0")));
    Ec2Instance box =
        new Ec2Instance(
            "ap-south-1",
            "i-1",
            UntrustedText.of("box"),
            "t3.micro",
            "running",
            Optional.empty(),
            List.of("sg-ssh"));
    List<Finding> f =
        new PortsOpenCheck()
            .evaluate(
                inventory()
                    .add(Kinds.SECURITY_GROUPS, List.of(ssh, range, all, mine, web))
                    .add(Kinds.EC2_INSTANCES, List.of(box))
                    .build());
    assertEquals(
        List.of("sg-ssh", "sg-range", "sg-all"),
        f.stream().map(x -> x.evidence().get("groupId")).toList());
    assertEquals("1", f.get(0).evidence().get("attachedInstances"));
    assertEquals("3389", f.get(1).evidence().get("openPorts"));
    assertEquals("22,3389", f.get(2).evidence().get("openPorts"));
    FixPlaceholders.assertResolvable(f);
  }

  // ---- s3-public

  @Test
  void publicPolicyWithoutARestrictingBlockIsFlagged() {
    List<S3Bucket> buckets =
        List.of(
            new S3Bucket("open", "ap-south-1", true, Optional.empty()),
            new S3Bucket("open-off", "ap-south-1", true, Optional.of(ALL_OFF)),
            new S3Bucket("blocked", "ap-south-1", true, Optional.of(ALL_ON)),
            new S3Bucket("private", "ap-south-1", false, Optional.empty()));
    List<Finding> f =
        new S3PublicCheck()
            .evaluate(
                inventory()
                    .add(Kinds.S3_BUCKETS, buckets)
                    .add(
                        Kinds.ACCOUNT_PUBLIC_ACCESS_BLOCK,
                        List.of(new AccountPublicAccessBlock(Optional.empty())))
                    .build());
    assertEquals(
        List.of("arn:aws:s3:::open", "arn:aws:s3:::open-off"),
        f.stream().map(Finding::resourceKey).toList());
    FixPlaceholders.assertResolvable(f);
  }

  @Test
  void anAccountLevelBlockCoversEveryBucket() {
    assertTrue(
        new S3PublicCheck()
            .evaluate(
                inventory()
                    .add(
                        Kinds.S3_BUCKETS,
                        List.of(new S3Bucket("open", "ap-south-1", true, Optional.empty())))
                    .add(
                        Kinds.ACCOUNT_PUBLIC_ACCESS_BLOCK,
                        List.of(new AccountPublicAccessBlock(Optional.of(ALL_ON))))
                    .build())
            .isEmpty());
  }

  private static IamUser user(String name, boolean mfa) {
    return new IamUser(
        "arn:aws:iam::111122223333:user/" + name,
        name,
        UntrustedText.of(name),
        mfa,
        List.of(),
        List.of());
  }

  private static AccessKey key(String id, String status, int ageDays) {
    return new AccessKey(id, status, Optional.of(NOW.minus(Duration.ofDays(ageDays))));
  }

  private static SecurityGroup group(String id, IngressRule rule) {
    return new SecurityGroup("ap-south-1", id, UntrustedText.of(id), List.of(rule));
  }
}
