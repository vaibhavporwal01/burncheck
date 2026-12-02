package com.burncheck.scanner.application.port;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Where one account read spent its time, for the scan's timing log line. Keys are short service
 * names ("ec2"), never regions with account ids or resource names.
 *
 * @param regions time to list the enabled regions
 * @param byService summed call time per service across every region (time spent waiting for a
 *     permit is not included)
 */
public record ReadTimings(Duration regions, Map<String, Duration> byService) {

  public static final ReadTimings NONE = new ReadTimings(Duration.ZERO, Map.of());

  public ReadTimings {
    Objects.requireNonNull(regions);
    byService = Map.copyOf(byService);
  }

  /** The {@code n} services with the most summed time, slowest first, as {@code ec2:1234ms}. */
  public String slowest(int n) {
    List<Map.Entry<String, Duration>> sorted =
        byService.entrySet().stream()
            .sorted(
                Map.Entry.<String, Duration>comparingByValue(Comparator.reverseOrder())
                    .thenComparing(Map.Entry.comparingByKey()))
            .limit(n)
            .toList();
    return sorted.stream()
        .map(e -> e.getKey() + ":" + e.getValue().toMillis() + "ms")
        .collect(Collectors.joining(","));
  }
}
