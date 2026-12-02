package com.burncheck.api.adapters.dynamo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.api.domain.fx.FxQuote;
import com.burncheck.api.domain.fx.FxRate;
import com.burncheck.store.Tables;
import com.burncheck.store.testing.DynamoDbLocal;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;

/** DynamoDB Local (Docker required). Each test gets fresh tables. */
class DynamoFxRepositoryTest {

  private static final FxQuote QUOTE =
      new FxQuote(new BigDecimal("92.99"), LocalDate.of(2026, 12, 2));
  private static final Instant AT = Instant.parse("2026-12-02T16:30:00Z");

  private DynamoFxRepository repository;

  @BeforeEach
  void tables() {
    var client = DynamoDbLocal.start();
    String prefix = DynamoDbLocal.createAllTables(client);
    repository =
        new DynamoFxRepository(
            DynamoDbEnhancedClient.builder().dynamoDbClient(client).build(),
            Tables.REFERENCE.tableName(prefix));
  }

  @Test
  void emptyUntilTheFirstGoodRate() {
    assertEquals(Optional.empty(), repository.find());
    repository.markFailed(AT);
    assertEquals(Optional.empty(), repository.find());
  }

  @Test
  void storesTheRateAsAnExactDecimal() {
    repository.saveGood(QUOTE, AT);
    FxRate rate = repository.find().orElseThrow();
    assertEquals(QUOTE, rate.quote());
    assertEquals(AT, rate.fetchedAt());
    assertFalse(rate.stale());
  }

  @Test
  void aFailedAttemptKeepsTheRateAndMarksItStale() {
    repository.saveGood(QUOTE, AT);
    repository.markFailed(AT.plusSeconds(86_400));

    FxRate rate = repository.find().orElseThrow();
    assertEquals(QUOTE, rate.quote());
    assertEquals(AT, rate.fetchedAt());
    assertTrue(rate.stale());

    repository.saveGood(QUOTE, AT.plusSeconds(2 * 86_400));
    assertFalse(repository.find().orElseThrow().stale());
  }
}
