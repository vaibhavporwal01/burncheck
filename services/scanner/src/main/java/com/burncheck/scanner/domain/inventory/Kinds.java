package com.burncheck.scanner.domain.inventory;

/** Every resource kind the collectors read. */
public final class Kinds {

  public static final ResourceKind<AccountSummary> ACCOUNT_SUMMARY =
      new ResourceKind<>("iam.account-summary", "iam", true, AccountSummary.class);

  public static final ResourceKind<Trail> TRAILS =
      new ResourceKind<>("cloudtrail.trails", "cloudtrail", true, Trail.class);

  public static final ResourceKind<Ec2Instance> EC2_INSTANCES =
      new ResourceKind<>("ec2.instances", "ec2", false, Ec2Instance.class);

  private Kinds() {}
}
