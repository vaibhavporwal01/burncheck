package com.burncheck.scanner.adapters.collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.burncheck.scanner.adapters.aws.StubClients;
import com.burncheck.scanner.domain.inventory.Trail;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.services.cloudtrail.CloudTrailClient;
import software.amazon.awssdk.services.cloudtrail.model.DescribeTrailsRequest;
import software.amazon.awssdk.services.cloudtrail.model.DescribeTrailsResponse;
import software.amazon.awssdk.services.cloudtrail.model.GetTrailStatusRequest;
import software.amazon.awssdk.services.cloudtrail.model.GetTrailStatusResponse;

class TrailCollectorTest {

  private static final String T1 = "arn:aws:cloudtrail:us-east-1:111122223333:trail/main";
  private static final String T2 = "arn:aws:cloudtrail:ap-south-1:111122223333:trail/old";

  @Test
  void readsEveryTrailsStatusInItsHomeRegion() {
    StubClients clients = new StubClients();
    clients.cloudTrail.put("us-east-1", client(Map.of(T1, true), true));
    clients.cloudTrail.put("ap-south-1", client(Map.of(T2, false), false));

    List<Trail> trails = new TrailCollector().collect(clients, "us-east-1");

    assertEquals(
        List.of(new Trail(T1, "us-east-1", true, true), new Trail(T2, "ap-south-1", false, false)),
        trails);
  }

  @Test
  void anUnreadableStatusFailsTheWholeCollector() {
    StubClients clients = new StubClients();
    clients.cloudTrail.put("us-east-1", client(Map.of(T1, true), true));
    clients.cloudTrail.put("ap-south-1", client(Map.of(), false));

    assertThrows(
        AwsServiceException.class, () -> new TrailCollector().collect(clients, "us-east-1"));
  }

  /** In us-east-1 DescribeTrails lists both trails; each region answers status for its own. */
  private static CloudTrailClient client(Map<String, Boolean> logging, boolean lists) {
    return new CloudTrailClient() {
      @Override
      public DescribeTrailsResponse describeTrails(DescribeTrailsRequest request) {
        assertEquals(Boolean.TRUE, request.includeShadowTrails());
        if (!lists) {
          throw new AssertionError("only the control region lists trails");
        }
        return DescribeTrailsResponse.builder()
            .trailList(
                software.amazon.awssdk.services.cloudtrail.model.Trail.builder()
                    .trailARN(T1)
                    .homeRegion("us-east-1")
                    .isMultiRegionTrail(true)
                    .build(),
                software.amazon.awssdk.services.cloudtrail.model.Trail.builder()
                    .trailARN(T2)
                    .homeRegion("ap-south-1")
                    .isMultiRegionTrail(false)
                    .build())
            .build();
      }

      @Override
      public GetTrailStatusResponse getTrailStatus(GetTrailStatusRequest request) {
        Boolean on = logging.get(request.name());
        if (on == null) {
          throw StubClients.error(400, "TrailNotFoundException");
        }
        return GetTrailStatusResponse.builder().isLogging(on).build();
      }

      @Override
      public String serviceName() {
        return "cloudtrail";
      }

      @Override
      public void close() {}
    };
  }
}
