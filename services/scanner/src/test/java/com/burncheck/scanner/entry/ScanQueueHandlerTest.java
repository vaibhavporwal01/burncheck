package com.burncheck.scanner.entry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.burncheck.scanner.application.RunScan;
import com.burncheck.scanner.application.port.Lease;
import com.burncheck.scanner.application.port.ScanLease;
import com.burncheck.scanner.domain.ScanOutcome;
import com.burncheck.scanner.domain.ScanRequest;
import com.burncheck.scanner.domain.checks.Checks;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ScanQueueHandlerTest {

  private static final String LINK = "0193a1b2-7c4d-7e8f-9a0b-1c2d3e4f5a6b";
  private static final String SCAN = "0193a1b2-7c4d-7e8f-9a0b-aaaaaaaaaaaa";

  private final List<ScanRequest> seen = new ArrayList<>();
  private boolean killSwitchReadable = true;

  /** A RunScan whose lease always succeeds and whose kill switch either blocks or fails. */
  private RunScan runScan() {
    ScanLease leases =
        new ScanLease() {
          @Override
          public Optional<Lease> acquire(ScanRequest r, String a, Instant n, Instant u) {
            seen.add(r);
            return Optional.of(new Lease(r.uid(), r.scanId(), a));
          }

          @Override
          public boolean release(Lease lease) {
            return true;
          }

          @Override
          public boolean finish(Lease lease, ScanOutcome outcome) {
            return true;
          }
        };
    return new RunScan(
        leases,
        (uid, linkId) -> Optional.empty(),
        () -> {
          if (!killSwitchReadable) {
            throw new com.burncheck.scanner.application.port.RetryableScanException("x", null);
          }
          return false;
        },
        target -> {
          throw new AssertionError("never assumes");
        },
        regions -> com.burncheck.scanner.domain.pricing.PriceTable.EMPTY,
        Checks.ALL,
        Clock.systemUTC(),
        () -> "attempt",
        Duration.ofMinutes(11),
        Duration.ofMinutes(8),
        (s, m) -> {});
  }

  @Test
  void aValidMessageRunsTheScanAndIsAcknowledged() {
    SQSBatchResponse response =
        new ScanQueueHandler(runScan())
            .handleRequest(event(message("m-1", body("uid1", LINK, SCAN))), null);

    assertTrue(response.getBatchItemFailures().isEmpty());
    assertEquals(List.of(new ScanRequest("uid1", LINK, SCAN)), seen);
  }

  @Test
  void aRetryableOutcomeIsReportedAsABatchItemFailure() {
    killSwitchReadable = false;
    // The link reader returns empty, so make the link exist for this case.
    RunScan retrying =
        new RunScan(
            new ScanLease() {
              @Override
              public Optional<Lease> acquire(ScanRequest r, String a, Instant n, Instant u) {
                return Optional.of(new Lease(r.uid(), r.scanId(), a));
              }

              @Override
              public boolean release(Lease lease) {
                return true;
              }

              @Override
              public boolean finish(Lease lease, ScanOutcome outcome) {
                return true;
              }
            },
            (uid, linkId) -> {
              throw new com.burncheck.scanner.application.port.RetryableScanException("x", null);
            },
            () -> true,
            target -> null,
            regions -> com.burncheck.scanner.domain.pricing.PriceTable.EMPTY,
            Checks.ALL,
            Clock.systemUTC(),
            () -> "attempt",
            Duration.ofMinutes(11),
            Duration.ofMinutes(8),
            (s, m) -> {});

    SQSBatchResponse response =
        new ScanQueueHandler(retrying)
            .handleRequest(event(message("m-1", body("uid1", LINK, SCAN))), null);

    assertEquals(List.of("m-1"), ids(response));
  }

  @Test
  void malformedMessagesFailSoTheyReachTheDeadLetterQueue() {
    SQSBatchResponse response =
        new ScanQueueHandler(runScan())
            .handleRequest(
                event(
                    message(
                        "unknown-field",
                        "{\"uid\":\"u\",\"linkId\":\""
                            + LINK
                            + "\",\"scanId\":\""
                            + SCAN
                            + "\",\"roleArn\":\"x\"}"),
                    message("missing-field", "{\"uid\":\"u\",\"linkId\":\"" + LINK + "\"}"),
                    message("bad-uuid", body("u", "not-a-uuid", SCAN)),
                    message("trailing", body("u", LINK, SCAN) + " {}"),
                    message("not-json", "hello"),
                    message("null-body", null),
                    message("ok", body("u", LINK, SCAN))),
                null);

    assertEquals(
        List.of("unknown-field", "missing-field", "bad-uuid", "trailing", "not-json", "null-body"),
        ids(response));
    assertEquals(1, seen.size());
  }

  @Test
  void parseNeverEchoesTheBody() {
    IllegalArgumentException e =
        assertThrows(
            IllegalArgumentException.class, () -> ScanQueueHandler.parse("{\"secret\":1}"));
    assertTrue(!e.getMessage().contains("secret"), e.getMessage());
  }

  @Test
  void anEmptyEventHasNoFailures() {
    ScanQueueHandler handler = new ScanQueueHandler(runScan());
    assertTrue(handler.handleRequest(new SQSEvent(), null).getBatchItemFailures().isEmpty());
    assertTrue(handler.handleRequest(null, null).getBatchItemFailures().isEmpty());
  }

  @Test
  void wiringRefusesToStartWithoutItsSettings() {
    IllegalStateException e =
        assertThrows(IllegalStateException.class, () -> ScannerWiring.build(Map.of()));
    assertTrue(e.getMessage().contains(ScannerWiring.SCANS_TABLE));
  }

  private static String body(String uid, String linkId, String scanId) {
    return "{\"uid\":\"" + uid + "\",\"linkId\":\"" + linkId + "\",\"scanId\":\"" + scanId + "\"}";
  }

  private static SQSEvent event(SQSEvent.SQSMessage... messages) {
    SQSEvent event = new SQSEvent();
    event.setRecords(List.of(messages));
    return event;
  }

  private static SQSEvent.SQSMessage message(String id, String body) {
    SQSEvent.SQSMessage message = new SQSEvent.SQSMessage();
    message.setMessageId(id);
    message.setBody(body);
    return message;
  }

  private static List<String> ids(SQSBatchResponse response) {
    return response.getBatchItemFailures().stream()
        .map(SQSBatchResponse.BatchItemFailure::getItemIdentifier)
        .toList();
  }
}
