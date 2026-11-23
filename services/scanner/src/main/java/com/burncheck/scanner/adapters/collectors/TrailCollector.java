package com.burncheck.scanner.adapters.collectors;

import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import com.burncheck.scanner.domain.inventory.Trail;
import java.util.ArrayList;
import java.util.List;
import software.amazon.awssdk.services.cloudtrail.model.GetTrailStatusResponse;

/**
 * cloudtrail:DescribeTrails (with shadow trails, so one call sees every region's trails) and
 * cloudtrail:GetTrailStatus for each, in the trail's home region. If any status cannot be read the
 * whole collector fails: a half-read list could wrongly report CloudTrail as off.
 */
public final class TrailCollector implements Collector<Trail> {

  @Override
  public ResourceKind<Trail> kind() {
    return Kinds.TRAILS;
  }

  @Override
  public List<Trail> collect(AwsClients clients, String region) {
    List<Trail> trails = new ArrayList<>();
    for (var trail :
        clients.cloudTrail(region).describeTrails(r -> r.includeShadowTrails(true)).trailList()) {
      String home = trail.homeRegion() == null ? region : trail.homeRegion();
      GetTrailStatusResponse status =
          clients.cloudTrail(home).getTrailStatus(r -> r.name(trail.trailARN()));
      trails.add(
          new Trail(
              trail.trailARN(),
              home,
              Boolean.TRUE.equals(trail.isMultiRegionTrail()),
              Boolean.TRUE.equals(status.isLogging())));
    }
    return trails;
  }
}
