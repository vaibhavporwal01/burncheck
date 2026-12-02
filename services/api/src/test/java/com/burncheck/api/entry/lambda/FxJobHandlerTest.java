package com.burncheck.api.entry.lambda;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.burncheck.api.application.fx.RefreshFxRate;
import com.burncheck.api.application.port.FxRepository;
import com.burncheck.api.application.port.FxUnavailableException;
import com.burncheck.api.domain.fx.FxQuote;
import com.burncheck.api.domain.fx.FxRate;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FxJobHandlerTest {

  private static final Instant NOW = Instant.parse("2026-12-02T16:30:00Z");

  @Test
  void aFreshRateSucceeds() throws Exception {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    handler(true).handleRequest(new ByteArrayInputStream(new byte[0]), out, null);
    assertEquals("{\"outcome\":\"FRESH\"}", out.toString(StandardCharsets.UTF_8));
  }

  @Test
  void aStaleOrMissingRateFailsTheRunSoTheAlarmFires() {
    assertThrows(
        IllegalStateException.class,
        () ->
            handler(false)
                .handleRequest(
                    new ByteArrayInputStream(new byte[0]), new ByteArrayOutputStream(), null));
  }

  @Test
  void refusesToStartWithoutTheTableName() {
    assertThrows(IllegalStateException.class, () -> FxJobHandler.build(Map.of()));
  }

  private static FxJobHandler handler(boolean sourceWorks) {
    FxRepository none =
        new FxRepository() {
          @Override
          public Optional<FxRate> find() {
            return Optional.empty();
          }

          @Override
          public void saveGood(FxQuote quote, Instant fetchedAt) {}

          @Override
          public void markFailed(Instant attemptedAt) {}
        };
    return new FxJobHandler(
        new RefreshFxRate(
            () -> {
              if (!sourceWorks) {
                throw new FxUnavailableException("HTTP 503");
              }
              return new FxQuote(new BigDecimal("92.99"), LocalDate.of(2026, 12, 2));
            },
            none,
            Clock.fixed(NOW, ZoneOffset.UTC)));
  }
}
