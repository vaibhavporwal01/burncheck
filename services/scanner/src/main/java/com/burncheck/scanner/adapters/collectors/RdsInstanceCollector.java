package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.RdsInstance;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;

/** rds:DescribeDBInstances in one region. */
public final class RdsInstanceCollector implements Collector<RdsInstance> {

  @Override
  public ResourceKind<RdsInstance> kind() {
    return Kinds.RDS_INSTANCES;
  }

  @Override
  public List<RdsInstance> collect(AwsClients clients, String region) {
    return clients.rds(region).describeDBInstancesPaginator(r -> {}).dbInstances().stream()
        .map(d ->
            new RdsInstance(
                region,
                d.dbInstanceArn(),
                UntrustedText.of(d.dbInstanceIdentifier()),
                d.engine(),
                d.dbInstanceClass(),
                d.dbInstanceStatus(),
                Boolean.TRUE.equals(d.multiAZ()),
                d.allocatedStorage() == null ? 0 : d.allocatedStorage(),
                d.storageType() == null ? "" : d.storageType()))
        .toList();
  }
}
