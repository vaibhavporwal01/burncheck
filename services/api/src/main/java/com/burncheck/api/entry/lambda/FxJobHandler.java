package com.burncheck.api.entry.lambda;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestStreamHandler;
import com.burncheck.api.adapters.dynamo.DynamoFxRepository;
import com.burncheck.api.adapters.fx.FrankfurterFxSource;
import com.burncheck.api.application.fx.RefreshFxRate;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

/**
 * Lambda entry point for the daily FX job (EventBridge Scheduler). Plain Java: it does not start
 * Spring. A run that could not refresh the rate keeps the last good one, marks it stale and fails,
 * so the alarm fires.
 */
public final class FxJobHandler implements RequestStreamHandler {

  static final String REFERENCE_TABLE = "REFERENCE_TABLE";

  private final RefreshFxRate refresh;

  /** Used by Lambda: builds everything once, at init (SnapStart). No connection is opened here. */
  public FxJobHandler() {
    this(build(System.getenv()));
  }

  FxJobHandler(RefreshFxRate refresh) {
    this.refresh = Objects.requireNonNull(refresh);
  }

  static RefreshFxRate build(Map<String, String> env) {
    String table = env.get(REFERENCE_TABLE);
    if (table == null || table.isBlank()) {
      throw new IllegalStateException("missing environment variable " + REFERENCE_TABLE);
    }
    DynamoDbEnhancedClient dynamo =
        DynamoDbEnhancedClient.builder()
            .dynamoDbClient(
                DynamoDbClient.builder().httpClient(UrlConnectionHttpClient.create()).build())
            .build();
    return new RefreshFxRate(
        new FrankfurterFxSource(
            FrankfurterFxSource.defaultClient(), FrankfurterFxSource.DEFAULT_URL),
        new DynamoFxRepository(dynamo, table),
        Clock.systemUTC());
  }

  @Override
  public void handleRequest(InputStream input, OutputStream output, Context context)
      throws java.io.IOException {
    RefreshFxRate.Outcome outcome = refresh.run();
    System.out.println("fx: " + outcome);
    if (outcome != RefreshFxRate.Outcome.FRESH) {
      throw new IllegalStateException("fx job: rate not refreshed (" + outcome + ")");
    }
    output.write(("{\"outcome\":\"" + outcome + "\"}").getBytes(StandardCharsets.UTF_8));
  }
}
