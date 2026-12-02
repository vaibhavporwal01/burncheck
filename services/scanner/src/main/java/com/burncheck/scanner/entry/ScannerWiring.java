package com.burncheck.scanner.entry;

import com.burncheck.scanner.adapters.aws.AwsAccountReader;
import com.burncheck.scanner.adapters.aws.SessionClients;
import com.burncheck.scanner.adapters.aws.SsmKillSwitch;
import com.burncheck.scanner.adapters.aws.StsRoleAssumer;
import com.burncheck.scanner.adapters.collectors.Collectors;
import com.burncheck.scanner.adapters.dynamo.DynamoLinkReader;
import com.burncheck.scanner.adapters.dynamo.DynamoPriceTable;
import com.burncheck.scanner.adapters.dynamo.DynamoScanLease;
import com.burncheck.scanner.application.CachedPriceTable;
import com.burncheck.scanner.application.RunScan;
import com.burncheck.scanner.domain.checks.Checks;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.sts.StsClient;

/**
 * Builds the scanner from its environment. Every value is a non-secret name or number set by infra
 * ScanStack; the only secret, each link's ExternalId, is read from the links table per scan.
 */
final class ScannerWiring {

  static final String LINKS_TABLE = "LINKS_TABLE";
  static final String SCANS_TABLE = "SCANS_TABLE";
  static final String REFERENCE_TABLE = "REFERENCE_TABLE";
  static final String KILL_SWITCH_PARAMETER = "KILL_SWITCH_PARAMETER";
  static final String LEASE_SECONDS = "LEASE_SECONDS";
  static final String SCAN_BUDGET_SECONDS = "SCAN_BUDGET_SECONDS";

  private ScannerWiring() {}

  static RunScan fromEnvironment() {
    return build(System.getenv());
  }

  static RunScan build(Map<String, String> env) {
    // Read every setting first, so a missing one fails before any client is built.
    String scansTable = required(env, SCANS_TABLE);
    String linksTable = required(env, LINKS_TABLE);
    String referenceTable = required(env, REFERENCE_TABLE);
    String killSwitchParameter = required(env, KILL_SWITCH_PARAMETER);
    Duration lease = Duration.ofSeconds(Long.parseLong(required(env, LEASE_SECONDS)));
    Duration budget = Duration.ofSeconds(Long.parseLong(required(env, SCAN_BUDGET_SECONDS)));

    // Our own account's clients: region and credentials from the Lambda environment.
    SdkHttpClient http = UrlConnectionHttpClient.create();
    DynamoDbEnhancedClient dynamo =
        DynamoDbEnhancedClient.builder()
            .dynamoDbClient(DynamoDbClient.builder().httpClient(http).build())
            .build();
    SsmClient ssm = SsmClient.builder().httpClient(http).build();
    StsClient sts = StsClient.builder().httpClient(http).build();
    Clock clock = Clock.systemUTC();

    return new RunScan(
        new DynamoScanLease(dynamo, scansTable),
        new DynamoLinkReader(dynamo, linksTable),
        new SsmKillSwitch(ssm, killSwitchParameter),
        new StsRoleAssumer(
            sts,
            (session, target) ->
                new AwsAccountReader(
                    new SessionClients(session, target.accountId()),
                    target.accountId(),
                    Collectors.GLOBAL,
                    Collectors.REGIONAL,
                    clock)),
        new CachedPriceTable(new DynamoPriceTable(dynamo, referenceTable), clock),
        Checks.ALL,
        clock,
        () -> UUID.randomUUID().toString(),
        lease,
        budget,
        (scanId, message) -> System.out.println("scan " + scanId + ": " + message));
  }

  private static String required(Map<String, String> env, String name) {
    String value = env.get(name);
    if (value == null || value.isBlank()) {
      throw new IllegalStateException("missing environment variable " + name);
    }
    return value;
  }
}
