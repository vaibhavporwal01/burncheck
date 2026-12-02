package com.burncheck.scanner.entry;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestStreamHandler;
import com.burncheck.scanner.application.RefreshPrices;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/**
 * Lambda entry point for the weekly pricing job (EventBridge Scheduler). The event body is ignored.
 * Any region and service that failed makes the invocation fail after the rest are written, so the
 * error alarm fires; the failed items keep last week's prices.
 */
public final class PricingJobHandler implements RequestStreamHandler {

  private final RefreshPrices refresh;
  private final List<String> regions;

  /** Used by Lambda: builds everything once, at init (SnapStart). */
  public PricingJobHandler() {
    this(PricingWiring.fromEnvironment(), PricingWiring.commercialRegions());
  }

  PricingJobHandler(RefreshPrices refresh, List<String> regions) {
    this.refresh = Objects.requireNonNull(refresh);
    this.regions = List.copyOf(regions);
  }

  @Override
  public void handleRequest(InputStream input, OutputStream output, Context context)
      throws java.io.IOException {
    RefreshPrices.Result result = refresh.run(regions);
    String line =
        "pricing: regions="
            + regions.size()
            + " written="
            + result.written()
            + " notOffered="
            + result.notOffered()
            + " retried="
            + result.retried()
            + " failed="
            + result.failed();
    System.out.println(line);
    if (!result.failed().isEmpty()) {
      throw new IllegalStateException(
          "pricing job: " + result.failed().size() + " region and service reads failed");
    }
    output.write(("{\"written\":" + result.written() + "}").getBytes(StandardCharsets.UTF_8));
  }
}
