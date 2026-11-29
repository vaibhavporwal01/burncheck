package com.burncheck.scanner.domain.inventory;

import java.util.Set;

/**
 * A CloudWatch alarm in us-east-1 (cloudwatch:DescribeAlarms), with every metric it watches,
 * including the metrics of a metric math alarm.
 *
 * @param metrics {@code namespace|metricName} pairs
 */
public record MetricAlarm(String name, Set<String> metrics) {
  public MetricAlarm {
    metrics = Set.copyOf(metrics);
  }
}
