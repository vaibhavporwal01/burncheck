package com.burncheck.scanner.adapters.collectors;

import com.burncheck.scanner.adapters.aws.AwsAccountReader;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.MetricAlarm;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import software.amazon.awssdk.services.cloudwatch.model.AlarmType;
import software.amazon.awssdk.services.cloudwatch.model.MetricDataQuery;

/**
 * cloudwatch:DescribeAlarms in us-east-1, where AWS publishes billing metrics. Records every metric
 * alarm with the metrics it watches; the check decides which ones are billing alarms.
 */
public final class BillingRegionAlarmCollector implements Collector<MetricAlarm> {

  @Override
  public ResourceKind<MetricAlarm> kind() {
    return Kinds.BILLING_REGION_ALARMS;
  }

  @Override
  public List<MetricAlarm> collect(AwsClients clients, String region) {
    return clients
        .cloudWatch(AwsAccountReader.CONTROL_REGION)
        .describeAlarmsPaginator(r -> r.alarmTypes(AlarmType.METRIC_ALARM))
        .metricAlarms()
        .stream()
        .map(a -> {
          Set<String> metrics = new HashSet<>();
          if (a.metricName() != null) {
            metrics.add(a.namespace() + "|" + a.metricName());
          }
          for (MetricDataQuery q : a.metrics()) {
            if (q.metricStat() != null && q.metricStat().metric() != null) {
              metrics.add(
                  q.metricStat().metric().namespace() + "|" + q.metricStat().metric().metricName());
            }
          }
          return new MetricAlarm(a.alarmName(), metrics);
        })
        .toList();
  }
}
