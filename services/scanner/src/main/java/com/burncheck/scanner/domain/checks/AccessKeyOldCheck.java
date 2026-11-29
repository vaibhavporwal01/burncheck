package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.AccessKey;
import com.burncheck.scanner.domain.inventory.IamUser;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * An active access key older than {@link #MAX_AGE}. Evidence shows only its last four characters.
 */
public final class AccessKeyOldCheck implements Check {

  static final Duration MAX_AGE = Duration.ofDays(90);

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.ACCESS_KEY_OLD;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    Instant cutoff = inventory.readAt().minus(MAX_AGE);
    return inventory.all(Kinds.IAM_USERS).stream()
        .flatMap(user -> oldKeys(user, cutoff).map(key -> finding(user, key, inventory.readAt())))
        .toList();
  }

  private static Stream<AccessKey> oldKeys(IamUser user, Instant cutoff) {
    return user.accessKeys().stream()
        .filter(AccessKey::active)
        .filter(key -> key.created().map(c -> c.isBefore(cutoff)).orElse(false));
  }

  private Finding finding(IamUser user, AccessKey key, Instant now) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("keyLast4", key.last4());
    evidence.put("created", key.created().orElseThrow().toString());
    evidence.put(
        "ageDays", Long.toString(Duration.between(key.created().orElseThrow(), now).toDays()));
    return Findings.of(
        definition(),
        user.arn() + "|key|" + key.keyId(),
        CoverageGap.GLOBAL,
        user.name(),
        evidence);
  }
}
