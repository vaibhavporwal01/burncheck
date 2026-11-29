package com.burncheck.scanner.domain.checks;

import java.util.List;

/** Every check implementation the engine runs, one per active registry entry (ChecksTest). */
public final class Checks {

  public static final List<Check> ALL =
      List.of(new RootMfaCheck(), new CloudTrailOffCheck(), new Ec2RunningCheck());

  private Checks() {}
}
