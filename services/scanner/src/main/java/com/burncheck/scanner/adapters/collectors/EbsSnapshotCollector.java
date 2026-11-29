package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.EbsSnapshot;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;
import java.util.Optional;

/** ec2:DescribeSnapshots in one region, the account's own snapshots only. */
public final class EbsSnapshotCollector implements Collector<EbsSnapshot> {

  @Override
  public ResourceKind<EbsSnapshot> kind() {
    return Kinds.EBS_SNAPSHOTS;
  }

  @Override
  public List<EbsSnapshot> collect(AwsClients clients, String region) {
    return clients
        .ec2(region)
        .describeSnapshotsPaginator(r -> r.ownerIds("self").maxResults(1000))
        .snapshots()
        .stream()
        .map(s ->
            new EbsSnapshot(
                region,
                s.snapshotId(),
                UntrustedText.of(Ec2Tags.name(s.tags(), s.snapshotId())),
                Optional.ofNullable(s.startTime()),
                s.volumeSize() == null ? 0 : s.volumeSize()))
        .toList();
  }
}
