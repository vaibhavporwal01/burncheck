package com.burncheck.scanner.entry;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import java.util.List;

/**
 * Lambda entry point for the scan queue.
 *
 * <p>The scan engine arrives in prompt 9. Until then this fails closed: every message is reported
 * as a batch item failure, so SQS retries it and then moves it to the dead-letter queue, where the
 * alarm fires. Nothing is acknowledged as done when no scan ran, and message bodies are never
 * logged.
 */
public final class ScanQueueHandler implements RequestHandler<SQSEvent, SQSBatchResponse> {

  @Override
  public SQSBatchResponse handleRequest(SQSEvent event, Context context) {
    if (event == null || event.getRecords() == null) {
      return new SQSBatchResponse(List.of());
    }
    List<SQSBatchResponse.BatchItemFailure> failures =
        event.getRecords().stream()
            .map(record -> new SQSBatchResponse.BatchItemFailure(record.getMessageId()))
            .toList();
    return new SQSBatchResponse(failures);
  }
}
