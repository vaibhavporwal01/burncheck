package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.LogGroup;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;
import java.util.Optional;

/** logs:DescribeLogGroups in one region. */
public final class LogGroupCollector implements Collector<LogGroup> {

  @Override
  public ResourceKind<LogGroup> kind() {
    return Kinds.LOG_GROUPS;
  }

  @Override
  public List<LogGroup> collect(AwsClients clients, String region) {
    return clients.logs(region).describeLogGroupsPaginator(r -> {}).logGroups().stream()
        .map(g ->
            new LogGroup(
                region,
                g.arn(),
                UntrustedText.of(g.logGroupName()),
                Optional.ofNullable(g.retentionInDays()),
                g.storedBytes() == null ? 0L : g.storedBytes()))
        .toList();
  }
}
