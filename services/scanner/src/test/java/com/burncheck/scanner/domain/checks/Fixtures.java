package com.burncheck.scanner.domain.checks;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.inventory.Ec2Instance;
import com.burncheck.scanner.domain.inventory.Inventory;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Small inventories for check tests. */
final class Fixtures {

  static final String ACCOUNT = "111122223333";

  /** When fixture inventories were "read". */
  static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

  private Fixtures() {}

  static Inventory.Builder inventory() {
    return Inventory.builder(ACCOUNT, List.of("ap-south-1", "us-east-1"), NOW);
  }

  static Ec2Instance ec2(String region, String id, String state) {
    return new Ec2Instance(
        region,
        id,
        UntrustedText.of("name-of-" + id),
        "t3.micro",
        state,
        Optional.of(Instant.parse("2026-11-01T00:00:00Z")),
        List.of());
  }
}
