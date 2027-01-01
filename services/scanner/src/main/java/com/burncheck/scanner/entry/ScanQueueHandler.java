package com.burncheck.scanner.entry;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.burncheck.scanner.application.RunScan;
import com.burncheck.scanner.domain.ScanRequest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Lambda entry point for the scan queue: parse each message strictly, run the scan, and report only
 * the messages that should be retried as batch item failures.
 *
 * <p>A malformed message is also reported as a failure, so it ends in the dead-letter queue where
 * the alarm fires, rather than being dropped silently. Message bodies are never logged.
 */
public final class ScanQueueHandler implements RequestHandler<SQSEvent, SQSBatchResponse> {

  private static final ObjectMapper JSON =
      new ObjectMapper()
          .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
          .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
          .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES);

  private final RunScan runScan;

  /** Used by Lambda: builds everything from the environment once, at init (SnapStart). */
  public ScanQueueHandler() {
    this(ScannerWiring.fromEnvironment());
    // Warm the SDK code paths before the snapshot, against an in-memory client (ScanPriming).
    // Only in a SnapStart init: elsewhere it would eat into the 10 s on-demand init limit.
    ScanPriming.primeIfSnapStart(System.getenv());
  }

  ScanQueueHandler(RunScan runScan) {
    this.runScan = Objects.requireNonNull(runScan);
  }

  @Override
  public SQSBatchResponse handleRequest(SQSEvent event, Context context) {
    if (event == null || event.getRecords() == null) {
      return new SQSBatchResponse(List.of());
    }
    List<SQSBatchResponse.BatchItemFailure> failures = new ArrayList<>();
    for (SQSEvent.SQSMessage message : event.getRecords()) {
      ScanRequest request;
      try {
        request = parse(message.getBody());
      } catch (IllegalArgumentException | NullPointerException e) {
        System.out.println(
            "scan message " + message.getMessageId() + " is malformed; sending to DLQ");
        failures.add(new SQSBatchResponse.BatchItemFailure(message.getMessageId()));
        continue;
      }
      if (runScan.run(request) == RunScan.Disposition.RETRY) {
        failures.add(new SQSBatchResponse.BatchItemFailure(message.getMessageId()));
      }
    }
    return new SQSBatchResponse(failures);
  }

  static ScanRequest parse(String body) {
    if (body == null) {
      throw new IllegalArgumentException("empty body");
    }
    ScanMessage message;
    try {
      message = JSON.readValue(body, ScanMessage.class);
    } catch (JsonProcessingException e) {
      // Jackson messages can quote the body; never pass them on.
      throw new IllegalArgumentException("not a scan message");
    }
    if (message == null) {
      throw new IllegalArgumentException("empty body");
    }
    return new ScanRequest(message.uid(), message.linkId(), message.scanId());
  }
}
