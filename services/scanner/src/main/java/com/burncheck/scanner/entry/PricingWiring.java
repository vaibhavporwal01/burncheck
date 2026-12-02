package com.burncheck.scanner.entry;

import com.burncheck.scanner.adapters.dynamo.DynamoPriceTable;
import com.burncheck.scanner.adapters.pricing.PriceListPriceSource;
import com.burncheck.scanner.application.RefreshPrices;
import com.burncheck.scanner.domain.pricing.PriceCatalog;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.awscore.retry.AwsRetryStrategy;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.pricing.PricingClient;

/** Builds the pricing job from its environment (names only, set by infra ScanStack). */
final class PricingWiring {

  static final String REFERENCE_TABLE = "REFERENCE_TABLE";

  /** The Price List query API has endpoints in us-east-1, eu-central-1 and ap-south-1 only. */
  static final String PRICING_REGION = "PRICING_REGION";

  static final int MAX_ATTEMPTS = 10;

  private PricingWiring() {}

  static RefreshPrices fromEnvironment() {
    return build(System.getenv());
  }

  static RefreshPrices build(Map<String, String> env) {
    String referenceTable = required(env, REFERENCE_TABLE);
    Region pricingRegion = Region.of(required(env, PRICING_REGION));

    SdkHttpClient http =
        UrlConnectionHttpClient.builder()
            .connectionTimeout(Duration.ofSeconds(5))
            .socketTimeout(Duration.ofSeconds(60))
            .build();
    PricingClient pricing =
        PricingClient.builder()
            .httpClient(http)
            .region(pricingRegion)
            .overrideConfiguration(
                ClientOverrideConfiguration.builder()
                    // Adaptive retry with more attempts than the default 3: the Price List
                    // throttles bursts, and a slower success beats a gap (NOTES, prompt 10a).
                    .retryStrategy(
                        AwsRetryStrategy.adaptiveRetryStrategy().toBuilder()
                            .maxAttempts(MAX_ATTEMPTS)
                            .build())
                    .apiCallTimeout(Duration.ofSeconds(90))
                    .build())
            .build();
    DynamoDbEnhancedClient dynamo =
        DynamoDbEnhancedClient.builder()
            .dynamoDbClient(DynamoDbClient.builder().httpClient(http).build())
            .build();
    return new RefreshPrices(
        new PriceListPriceSource(pricing),
        new DynamoPriceTable(dynamo, referenceTable),
        PriceCatalog.QUERIES,
        Clock.systemUTC());
  }

  /**
   * Every public commercial region the SDK knows. A region with no prices for a service just gets
   * no item; new regions arrive with SDK upgrades.
   */
  static List<String> commercialRegions() {
    return Region.regions().stream()
        .filter(r -> !r.isGlobalRegion())
        .filter(r -> r.metadata() != null && "aws".equals(r.metadata().partition().id()))
        .map(Region::id)
        .sorted()
        .toList();
  }

  private static String required(Map<String, String> env, String name) {
    String value = env.get(name);
    if (value == null || value.isBlank()) {
      throw new IllegalStateException("missing environment variable " + name);
    }
    return value;
  }
}
