package com.burncheck.scanner.entry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScanQueueHandlerTest {

  private final ScanQueueHandler handler = new ScanQueueHandler();

  @Test
  void reportsEveryMessageAsFailedUntilTheEngineExists() {
    SQSEvent event = new SQSEvent();
    event.setRecords(List.of(message("m-1"), message("m-2")));

    SQSBatchResponse response = handler.handleRequest(event, null);

    assertEquals(
        List.of("m-1", "m-2"),
        response.getBatchItemFailures().stream()
            .map(SQSBatchResponse.BatchItemFailure::getItemIdentifier)
            .toList());
  }

  @Test
  void anEmptyEventHasNoFailures() {
    assertTrue(handler.handleRequest(new SQSEvent(), null).getBatchItemFailures().isEmpty());
    assertTrue(handler.handleRequest(null, null).getBatchItemFailures().isEmpty());
  }

  private static SQSEvent.SQSMessage message(String id) {
    SQSEvent.SQSMessage message = new SQSEvent.SQSMessage();
    message.setMessageId(id);
    return message;
  }
}
