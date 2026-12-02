package com.burncheck.scanner.entry;

import com.burncheck.scanner.adapters.aws.AwsAccountReader;
import com.burncheck.scanner.adapters.aws.PrimingHttpClient;
import com.burncheck.scanner.adapters.aws.SessionClients;
import com.burncheck.scanner.adapters.collectors.Collector;
import com.burncheck.scanner.adapters.collectors.Collectors;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * SnapStart priming of the student-session code paths, run once at init, before the snapshot.
 *
 * <p>A restored instance used to spend its first scan JIT-compiling and class-loading the SDK: 41 s
 * cold against 18.5 s warm on dev (NOTES, prompt 10a). Priming runs every collector once, through
 * {@link SessionClients}, against an in-memory HTTP client, so client builders, endpoint rules,
 * SigV4 signing and request marshalling are warm in the snapshot.
 *
 * <p>Nothing real is touched. The credentials are fixed dummies, so no credentials provider reads
 * the environment. The HTTP client is in memory, so no socket, DNS lookup or connection exists. No
 * AWS account is called, and every client is closed afterwards. Everything is best effort: an
 * exception is swallowed, and priming can never fail init.
 *
 * <p>Priming runs only in a SnapStart snapshot init ({@link #primeIfSnapStart}). It adds about 5.5
 * s to init (8.3 to 8.8 s on dev), and an on-demand init is capped at 10 s, so any other init type
 * skips it (DECISIONS #74).
 */
final class ScanPriming {

  /** One regional and the control region: enough to load every service's code once. */
  static final String REGION = "ap-south-1";

  /** Set by Lambda for every init; {@value #SNAP_START} only while taking a SnapStart snapshot. */
  static final String INIT_TYPE_VARIABLE = "AWS_LAMBDA_INITIALIZATION_TYPE";

  static final String SNAP_START = "snap-start";

  private ScanPriming() {}

  /**
   * Primes when {@code environment} says this init is a SnapStart snapshot, and does nothing for
   * {@code on-demand}, {@code provisioned-concurrency}, a missing value or anything else.
   */
  static Optional<PrimingHttpClient> primeIfSnapStart(Map<String, String> environment) {
    if (!SNAP_START.equals(environment.get(INIT_TYPE_VARIABLE))) {
      System.out.println("scan priming: skipped (not a SnapStart init)");
      return Optional.empty();
    }
    PrimingHttpClient http = prime();
    System.out.println("scan priming: ran " + http.requests().size() + " requests in memory");
    return Optional.of(http);
  }

  /** Primes with a fresh in-memory client; returns it so callers can inspect what ran. */
  static PrimingHttpClient prime() {
    PrimingHttpClient http = new PrimingHttpClient();
    prime(http);
    return http;
  }

  static void prime(PrimingHttpClient http) {
    try (SessionClients clients = SessionClients.forPriming(http)) {
      run(Collectors.GLOBAL, clients, AwsAccountReader.CONTROL_REGION);
      run(Collectors.REGIONAL, clients, REGION);
      try {
        clients.ec2(AwsAccountReader.CONTROL_REGION).describeRegions(r -> r.allRegions(false));
      } catch (RuntimeException ignored) {
        // Best effort.
      }
    } catch (RuntimeException ignored) {
      // Priming must never fail init.
    }
  }

  private static void run(List<Collector<?>> collectors, SessionClients clients, String region) {
    for (Collector<?> collector : collectors) {
      try {
        collector.collect(clients, region);
      } catch (RuntimeException ignored) {
        // An empty 200 is not a valid body for every protocol; the request path is warm anyway.
      }
    }
  }
}
