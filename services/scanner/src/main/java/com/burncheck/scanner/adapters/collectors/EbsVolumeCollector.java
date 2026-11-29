package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.EbsVolume;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;

/** ec2:DescribeVolumes in one region. */
public final class EbsVolumeCollector implements Collector<EbsVolume> {

  @Override
  public ResourceKind<EbsVolume> kind() {
    return Kinds.EBS_VOLUMES;
  }

  @Override
  public List<EbsVolume> collect(AwsClients clients, String region) {
    return clients.ec2(region).describeVolumesPaginator(r -> r.maxResults(1000)).volumes().stream()
        .map(v ->
            new EbsVolume(
                region,
                v.volumeId(),
                UntrustedText.of(Ec2Tags.name(v.tags(), v.volumeId())),
                v.stateAsString(),
                v.size() == null ? 0 : v.size(),
                v.volumeTypeAsString()))
        .toList();
  }
}
