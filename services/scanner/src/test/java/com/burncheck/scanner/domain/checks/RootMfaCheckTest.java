package com.burncheck.scanner.domain.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.domain.Severity;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.AccountSummary;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.util.List;
import org.junit.jupiter.api.Test;

class RootMfaCheckTest {

  private final RootMfaCheck check = new RootMfaCheck();

  @Test
  void rootWithoutMfaIsHighWhenNoRootKeysExist() {
    List<Finding> findings =
        check.evaluate(
            Fixtures.inventory()
                .add(Kinds.ACCOUNT_SUMMARY, List.of(new AccountSummary(false, false)))
                .build());
    assertEquals(1, findings.size());
    assertEquals(Severity.HIGH, findings.get(0).severity());
    FixPlaceholders.assertResolvable(findings);
    assertEquals("arn:aws:iam::111122223333:root", findings.get(0).resourceKey());
    assertEquals("false", findings.get(0).evidence().get("rootAccessKeysPresent"));
  }

  @Test
  void rootWithoutMfaIsCriticalWhenRootKeysExist() {
    List<Finding> findings =
        check.evaluate(
            Fixtures.inventory()
                .add(Kinds.ACCOUNT_SUMMARY, List.of(new AccountSummary(false, true)))
                .build());
    assertEquals(1, findings.size());
    assertEquals(Severity.CRITICAL, findings.get(0).severity());
    assertEquals("true", findings.get(0).evidence().get("rootAccessKeysPresent"));
  }

  @Test
  void passesWithMfa() {
    assertTrue(
        check
            .evaluate(
                Fixtures.inventory()
                    .add(Kinds.ACCOUNT_SUMMARY, List.of(new AccountSummary(true, false)))
                    .build())
            .isEmpty());
  }

  @Test
  void saysNothingWhenTheSummaryCouldNotBeRead() {
    assertTrue(check.evaluate(Fixtures.inventory().build()).isEmpty());
  }
}
