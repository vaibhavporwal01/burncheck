package com.burncheck.scanner.domain.checks;

import static com.burncheck.scanner.domain.checks.Fixtures.NOW;
import static com.burncheck.scanner.domain.checks.Fixtures.inventory;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.domain.Severity;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.EbsSnapshot;
import com.burncheck.scanner.domain.inventory.EbsVolume;
import com.burncheck.scanner.domain.inventory.EksCluster;
import com.burncheck.scanner.domain.inventory.ElastiCacheCluster;
import com.burncheck.scanner.domain.inventory.ElasticIp;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.LoadBalancer;
import com.burncheck.scanner.domain.inventory.LogGroup;
import com.burncheck.scanner.domain.inventory.NatGateway;
import com.burncheck.scanner.domain.inventory.OpenSearchCollection;
import com.burncheck.scanner.domain.inventory.OpenSearchDomain;
import com.burncheck.scanner.domain.inventory.RdsInstance;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import com.burncheck.scanner.domain.inventory.SageMakerEndpoint;
import com.burncheck.scanner.domain.inventory.SageMakerNotebook;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CreditBurnerChecksTest {

  private static final String R = "ap-south-1";

  @Test
  void natGatewaysThatExistBill() {
    List<Finding> f =
        run(
            new NatGatewayCheck(),
            Kinds.NAT_GATEWAYS,
            List.of(nat("nat-1", "available"), nat("nat-2", "pending"), nat("nat-3", "deleted")));
    assertEquals(List.of("nat-1", "nat-2"), ids(f, "natGatewayId"));
    assertEquals(Severity.HIGH, f.get(0).severity());
    assertEquals("arn:aws:ec2:ap-south-1:111122223333:natgateway/nat-1", f.get(0).resourceKey());
  }

  @Test
  void onlyUnattachedElasticIps() {
    List<Finding> f =
        run(
            new PublicIpIdleCheck(),
            Kinds.ELASTIC_IPS,
            List.of(
                new ElasticIp(R, "eipalloc-1", "3.3.3.3", UntrustedText.of("a"), Optional.empty()),
                new ElasticIp(
                    R, "eipalloc-2", "4.4.4.4", UntrustedText.of("b"), Optional.of("eipassoc"))));
    assertEquals(List.of("eipalloc-1"), ids(f, "allocationId"));
    assertEquals(Severity.LOW, f.get(0).severity());
  }

  @Test
  void everyLoadBalancer() {
    List<Finding> f =
        run(
            new LoadBalancerCheck(),
            Kinds.LOAD_BALANCERS,
            List.of(
                new LoadBalancer(R, "arn:alb", UntrustedText.of("alb"), "application", "active"),
                new LoadBalancer(R, R + "|elb|old", UntrustedText.of("old"), "classic", "active")));
    assertEquals(List.of("arn:alb", R + "|elb|old"), f.stream().map(Finding::resourceKey).toList());
  }

  @Test
  void onlyAvailableVolumes() {
    List<Finding> f =
        run(
            new EbsUnattachedCheck(),
            Kinds.EBS_VOLUMES,
            List.of(
                new EbsVolume(R, "vol-1", UntrustedText.of("a"), "available", 8, "gp3"),
                new EbsVolume(R, "vol-2", UntrustedText.of("b"), "in-use", 8, "gp3")));
    assertEquals(List.of("vol-1"), ids(f, "volumeId"));
  }

  @Test
  void snapshotsOlderThan90Days() {
    List<Finding> f =
        run(
            new SnapshotOldCheck(),
            Kinds.EBS_SNAPSHOTS,
            List.of(snapshot("snap-old", 91), snapshot("snap-new", 89)));
    assertEquals(List.of("snap-old"), ids(f, "snapshotId"));
    assertEquals("91", f.get(0).evidence().get("ageDays"));
  }

  @Test
  void rdsUnlessBeingDeleted() {
    List<Finding> f =
        run(
            new RdsInstanceCheck(),
            Kinds.RDS_INSTANCES,
            List.of(rds("arn:a", "available"), rds("arn:b", "stopped"), rds("arn:c", "deleting")));
    assertEquals(List.of("arn:a", "arn:b"), f.stream().map(Finding::resourceKey).toList());
    assertEquals("stopped", f.get(1).evidence().get("status"));
  }

  @Test
  void everyEksClusterAndNoNameInEvidence() {
    List<Finding> f =
        run(
            new EksClusterCheck(),
            Kinds.EKS_CLUSTERS,
            List.of(new EksCluster(R, "demo", UntrustedText.of("demo"))));
    assertEquals("arn:aws:eks:ap-south-1:111122223333:cluster/demo", f.get(0).resourceKey());
    assertTrue(f.get(0).evidence().isEmpty());
    assertEquals(Severity.HIGH, f.get(0).severity());
  }

  @Test
  void sageMakerEndpointsAndNotebooksInService() {
    List<Finding> endpoints =
        run(
            new SageMakerEndpointCheck(),
            Kinds.SAGEMAKER_ENDPOINTS,
            List.of(
                new SageMakerEndpoint(
                    R, "arn:ep", UntrustedText.of("ep"), "InService", Optional.of(2)),
                new SageMakerEndpoint(
                    R, "arn:up", UntrustedText.of("up"), "Updating", Optional.empty())));
    assertEquals(List.of("arn:ep"), endpoints.stream().map(Finding::resourceKey).toList());
    assertEquals("2", endpoints.get(0).evidence().get("instances"));

    List<Finding> notebooks =
        run(
            new SageMakerNotebookCheck(),
            Kinds.SAGEMAKER_NOTEBOOKS,
            List.of(
                new SageMakerNotebook(
                    R, "arn:nb", UntrustedText.of("nb"), "InService", "ml.t3.medium"),
                new SageMakerNotebook(
                    R, "arn:st", UntrustedText.of("st"), "Stopped", "ml.t3.medium")));
    assertEquals(List.of("arn:nb"), notebooks.stream().map(Finding::resourceKey).toList());
    assertEquals(Severity.MEDIUM, notebooks.get(0).severity());
  }

  @Test
  void openSearchDomainsAndActiveCollections() {
    List<Finding> domains =
        run(
            new OpenSearchDomainCheck(),
            Kinds.OPENSEARCH_DOMAINS,
            List.of(new OpenSearchDomain(R, "search", UntrustedText.of("search"), "OpenSearch")));
    assertEquals("arn:aws:es:ap-south-1:111122223333:domain/search", domains.get(0).resourceKey());

    List<Finding> collections =
        run(
            new OpenSearchServerlessCheck(),
            Kinds.OPENSEARCH_COLLECTIONS,
            List.of(
                new OpenSearchCollection(R, "arn:c1", UntrustedText.of("c1"), "ACTIVE"),
                new OpenSearchCollection(R, "arn:c2", UntrustedText.of("c2"), "CREATING")));
    assertEquals(List.of("arn:c1"), collections.stream().map(Finding::resourceKey).toList());
  }

  @Test
  void elastiCacheUnlessBeingDeleted() {
    List<Finding> f =
        run(
            new ElastiCacheClusterCheck(),
            Kinds.ELASTICACHE_CLUSTERS,
            List.of(cache("arn:a", "available"), cache("arn:b", "deleting")));
    assertEquals(List.of("arn:a"), f.stream().map(Finding::resourceKey).toList());
  }

  @Test
  void logGroupsWithoutRetentionAreOneFindingPerRegion() {
    List<Finding> f =
        run(
            new LogGroupNoExpiryCheck(),
            Kinds.LOG_GROUPS,
            List.of(
                log(R, "arn:1", Optional.empty(), 100),
                log(R, "arn:2", Optional.empty(), 300),
                log(R, "arn:3", Optional.of(14), 999),
                log("us-east-1", "arn:4", Optional.empty(), 5)));
    assertEquals(
        List.of("ap-south-1|logs|no-expiry", "us-east-1|logs|no-expiry"),
        f.stream().map(Finding::resourceKey).toList());
    assertEquals("2", f.get(0).evidence().get("count"));
    assertEquals("400", f.get(0).evidence().get("storedBytes"));
    assertEquals("300", f.get(0).evidence().get("largestStoredBytes"));
  }

  /** Runs one check on one kind, and checks every finding's fix placeholders resolve. */
  private static <T> List<Finding> run(Check check, ResourceKind<T> kind, List<T> items) {
    Inventory inventory = inventory().add(kind, items).build();
    List<Finding> findings = check.evaluate(inventory);
    FixPlaceholders.assertResolvable(findings);
    assertTrue(check.evaluate(inventory().build()).isEmpty(), "nothing read, nothing flagged");
    return findings;
  }

  private static List<String> ids(List<Finding> findings, String key) {
    return findings.stream().map(f -> f.evidence().get(key)).toList();
  }

  private static NatGateway nat(String id, String state) {
    return new NatGateway(R, id, UntrustedText.of(id), state);
  }

  private static EbsSnapshot snapshot(String id, int ageDays) {
    return new EbsSnapshot(
        R, id, UntrustedText.of(id), Optional.of(NOW.minus(Duration.ofDays(ageDays))), 8);
  }

  private static RdsInstance rds(String arn, String status) {
    return new RdsInstance(
        R, arn, UntrustedText.of("db"), "postgres", "db.t3.micro", status, false, 20, "gp3");
  }

  private static ElastiCacheCluster cache(String arn, String status) {
    return new ElastiCacheCluster(
        R, arn, UntrustedText.of("c"), "redis", "cache.t3.micro", status, 1);
  }

  private static LogGroup log(String region, String arn, Optional<Integer> retention, long bytes) {
    return new LogGroup(region, arn, UntrustedText.of(arn), retention, bytes);
  }
}
