package com.burncheck.scanner.adapters.collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.StubClients;
import com.burncheck.scanner.domain.inventory.EbsSnapshot;
import com.burncheck.scanner.domain.inventory.EbsVolume;
import com.burncheck.scanner.domain.inventory.EksCluster;
import com.burncheck.scanner.domain.inventory.ElastiCacheCluster;
import com.burncheck.scanner.domain.inventory.ElasticIp;
import com.burncheck.scanner.domain.inventory.LoadBalancer;
import com.burncheck.scanner.domain.inventory.LogGroup;
import com.burncheck.scanner.domain.inventory.NatGateway;
import com.burncheck.scanner.domain.inventory.OpenSearchCollection;
import com.burncheck.scanner.domain.inventory.OpenSearchDomain;
import com.burncheck.scanner.domain.inventory.RdsInstance;
import com.burncheck.scanner.domain.inventory.SageMakerEndpoint;
import com.burncheck.scanner.domain.inventory.SageMakerNotebook;
import com.burncheck.scanner.domain.inventory.SecurityGroup;
import com.burncheck.scanner.domain.inventory.SecurityGroup.IngressRule;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.cloudwatchlogs.CloudWatchLogsClient;
import software.amazon.awssdk.services.cloudwatchlogs.model.DescribeLogGroupsRequest;
import software.amazon.awssdk.services.cloudwatchlogs.model.DescribeLogGroupsResponse;
import software.amazon.awssdk.services.ec2.Ec2Client;
import software.amazon.awssdk.services.ec2.model.Address;
import software.amazon.awssdk.services.ec2.model.DescribeAddressesRequest;
import software.amazon.awssdk.services.ec2.model.DescribeAddressesResponse;
import software.amazon.awssdk.services.ec2.model.DescribeNatGatewaysRequest;
import software.amazon.awssdk.services.ec2.model.DescribeNatGatewaysResponse;
import software.amazon.awssdk.services.ec2.model.DescribeSecurityGroupsRequest;
import software.amazon.awssdk.services.ec2.model.DescribeSecurityGroupsResponse;
import software.amazon.awssdk.services.ec2.model.DescribeSnapshotsRequest;
import software.amazon.awssdk.services.ec2.model.DescribeSnapshotsResponse;
import software.amazon.awssdk.services.ec2.model.DescribeVolumesRequest;
import software.amazon.awssdk.services.ec2.model.DescribeVolumesResponse;
import software.amazon.awssdk.services.ec2.model.IpPermission;
import software.amazon.awssdk.services.ec2.model.IpRange;
import software.amazon.awssdk.services.ec2.model.Ipv6Range;
import software.amazon.awssdk.services.ec2.model.Tag;
import software.amazon.awssdk.services.eks.EksClient;
import software.amazon.awssdk.services.eks.model.ListClustersRequest;
import software.amazon.awssdk.services.eks.model.ListClustersResponse;
import software.amazon.awssdk.services.elasticache.ElastiCacheClient;
import software.amazon.awssdk.services.elasticache.model.CacheCluster;
import software.amazon.awssdk.services.elasticache.model.DescribeCacheClustersRequest;
import software.amazon.awssdk.services.elasticache.model.DescribeCacheClustersResponse;
import software.amazon.awssdk.services.elasticloadbalancing.ElasticLoadBalancingClient;
import software.amazon.awssdk.services.elasticloadbalancing.model.LoadBalancerDescription;
import software.amazon.awssdk.services.elasticloadbalancingv2.ElasticLoadBalancingV2Client;
import software.amazon.awssdk.services.elasticloadbalancingv2.model.DescribeLoadBalancersRequest;
import software.amazon.awssdk.services.elasticloadbalancingv2.model.DescribeLoadBalancersResponse;
import software.amazon.awssdk.services.elasticloadbalancingv2.model.LoadBalancerState;
import software.amazon.awssdk.services.opensearch.OpenSearchClient;
import software.amazon.awssdk.services.opensearch.model.DomainInfo;
import software.amazon.awssdk.services.opensearch.model.ListDomainNamesRequest;
import software.amazon.awssdk.services.opensearch.model.ListDomainNamesResponse;
import software.amazon.awssdk.services.opensearchserverless.OpenSearchServerlessClient;
import software.amazon.awssdk.services.opensearchserverless.model.CollectionSummary;
import software.amazon.awssdk.services.opensearchserverless.model.ListCollectionsRequest;
import software.amazon.awssdk.services.opensearchserverless.model.ListCollectionsResponse;
import software.amazon.awssdk.services.rds.RdsClient;
import software.amazon.awssdk.services.rds.model.DBInstance;
import software.amazon.awssdk.services.rds.model.DescribeDbInstancesRequest;
import software.amazon.awssdk.services.rds.model.DescribeDbInstancesResponse;
import software.amazon.awssdk.services.sagemaker.SageMakerClient;
import software.amazon.awssdk.services.sagemaker.model.DescribeEndpointRequest;
import software.amazon.awssdk.services.sagemaker.model.DescribeEndpointResponse;
import software.amazon.awssdk.services.sagemaker.model.EndpointSummary;
import software.amazon.awssdk.services.sagemaker.model.ListEndpointsRequest;
import software.amazon.awssdk.services.sagemaker.model.ListEndpointsResponse;
import software.amazon.awssdk.services.sagemaker.model.ListNotebookInstancesRequest;
import software.amazon.awssdk.services.sagemaker.model.ListNotebookInstancesResponse;
import software.amazon.awssdk.services.sagemaker.model.NotebookInstanceSummary;
import software.amazon.awssdk.services.sagemaker.model.ProductionVariantSummary;

/** One test per regional collector: what each reads from a fixture response in ap-south-1. */
class RegionalCollectorsTest {

  private static final String R = "ap-south-1";
  private static final Instant T = Instant.parse("2026-01-01T00:00:00Z");

  private final StubClients clients = new StubClients();

  @Test
  void securityGroupsKeepEveryRuleSourceAndMarkAllTrafficWithMinusOne() {
    clients.ec2.put(
        R,
        new Ec2Stub() {
          @Override
          public DescribeSecurityGroupsResponse describeSecurityGroups(
              DescribeSecurityGroupsRequest request) {
            return DescribeSecurityGroupsResponse.builder()
                .securityGroups(
                    software.amazon.awssdk.services.ec2.model.SecurityGroup.builder()
                        .groupId("sg-1")
                        .groupName("web")
                        .ipPermissions(
                            IpPermission.builder()
                                .ipProtocol("tcp")
                                .fromPort(22)
                                .toPort(22)
                                .ipRanges(IpRange.builder().cidrIp("0.0.0.0/0").build())
                                .ipv6Ranges(Ipv6Range.builder().cidrIpv6("::/0").build())
                                .build(),
                            IpPermission.builder().ipProtocol("-1").build())
                        .build())
                .build();
          }
        });
    assertEquals(
        List.of(
            new SecurityGroup(
                R,
                "sg-1",
                UntrustedText.of("web"),
                List.of(
                    new IngressRule("tcp", 22, 22, List.of("0.0.0.0/0", "::/0")),
                    new IngressRule("-1", -1, -1, List.of())))),
        new SecurityGroupCollector().collect(clients, R));
  }

  @Test
  void natGatewaysUseTheirNameTag() {
    clients.ec2.put(
        R,
        new Ec2Stub() {
          @Override
          public DescribeNatGatewaysResponse describeNatGateways(
              DescribeNatGatewaysRequest request) {
            return DescribeNatGatewaysResponse.builder()
                .natGateways(
                    software.amazon.awssdk.services.ec2.model.NatGateway.builder()
                        .natGatewayId("nat-1")
                        .state("available")
                        .tags(Tag.builder().key("Name").value("lab-nat").build())
                        .build())
                .build();
          }
        });
    assertEquals(
        List.of(new NatGateway(R, "nat-1", UntrustedText.of("lab-nat"), "available")),
        new NatGatewayCollector().collect(clients, R));
  }

  @Test
  void elasticIpsRecordTheirAssociation() {
    clients.ec2.put(
        R,
        new Ec2Stub() {
          @Override
          public DescribeAddressesResponse describeAddresses(DescribeAddressesRequest request) {
            return DescribeAddressesResponse.builder()
                .addresses(
                    Address.builder().allocationId("eipalloc-1").publicIp("3.3.3.3").build(),
                    Address.builder()
                        .allocationId("eipalloc-2")
                        .publicIp("4.4.4.4")
                        .associationId("eipassoc-2")
                        .build())
                .build();
          }
        });
    assertEquals(
        List.of(
            new ElasticIp(
                R, "eipalloc-1", "3.3.3.3", UntrustedText.of("3.3.3.3"), Optional.empty()),
            new ElasticIp(
                R,
                "eipalloc-2",
                "4.4.4.4",
                UntrustedText.of("4.4.4.4"),
                Optional.of("eipassoc-2"))),
        new ElasticIpCollector().collect(clients, R));
  }

  @Test
  void loadBalancersComeFromBothApis() {
    clients.elbV2.put(
        R,
        new ElasticLoadBalancingV2Client() {
          @Override
          public DescribeLoadBalancersResponse describeLoadBalancers(
              DescribeLoadBalancersRequest request) {
            return DescribeLoadBalancersResponse.builder()
                .loadBalancers(
                    software.amazon.awssdk.services.elasticloadbalancingv2.model.LoadBalancer
                        .builder()
                        .loadBalancerArn("arn:alb")
                        .loadBalancerName("alb")
                        .type("application")
                        .state(LoadBalancerState.builder().code("active").build())
                        .build())
                .build();
          }

          @Override
          public String serviceName() {
            return "elbv2";
          }

          @Override
          public void close() {}
        });
    clients.elb.put(
        R,
        new ElasticLoadBalancingClient() {
          @Override
          public software.amazon.awssdk.services.elasticloadbalancing.model
                  .DescribeLoadBalancersResponse
              describeLoadBalancers(
                  software.amazon.awssdk.services.elasticloadbalancing.model
                          .DescribeLoadBalancersRequest
                      request) {
            return software.amazon.awssdk.services.elasticloadbalancing.model
                .DescribeLoadBalancersResponse.builder()
                .loadBalancerDescriptions(
                    LoadBalancerDescription.builder().loadBalancerName("old").build())
                .build();
          }

          @Override
          public String serviceName() {
            return "elb";
          }

          @Override
          public void close() {}
        });
    assertEquals(
        List.of(
            new LoadBalancer(R, "arn:alb", UntrustedText.of("alb"), "application", "active"),
            new LoadBalancer(R, R + "|elb|old", UntrustedText.of("old"), "classic", "active")),
        new LoadBalancerCollector().collect(clients, R));
  }

  @Test
  void volumesAndOwnSnapshots() {
    clients.ec2.put(
        R,
        new Ec2Stub() {
          @Override
          public DescribeVolumesResponse describeVolumes(DescribeVolumesRequest request) {
            return DescribeVolumesResponse.builder()
                .volumes(
                    software.amazon.awssdk.services.ec2.model.Volume.builder()
                        .volumeId("vol-1")
                        .state("available")
                        .size(8)
                        .volumeType("gp3")
                        .build())
                .build();
          }

          @Override
          public DescribeSnapshotsResponse describeSnapshots(DescribeSnapshotsRequest request) {
            assertEquals(List.of("self"), request.ownerIds());
            return DescribeSnapshotsResponse.builder()
                .snapshots(
                    software.amazon.awssdk.services.ec2.model.Snapshot.builder()
                        .snapshotId("snap-1")
                        .startTime(T)
                        .volumeSize(8)
                        .build())
                .build();
          }
        });
    assertEquals(
        List.of(new EbsVolume(R, "vol-1", UntrustedText.of("vol-1"), "available", 8, "gp3")),
        new EbsVolumeCollector().collect(clients, R));
    assertEquals(
        List.of(new EbsSnapshot(R, "snap-1", UntrustedText.of("snap-1"), Optional.of(T), 8)),
        new EbsSnapshotCollector().collect(clients, R));
  }

  @Test
  void rdsInstances() {
    clients.rds.put(
        R,
        new RdsClient() {
          @Override
          public DescribeDbInstancesResponse describeDBInstances(
              DescribeDbInstancesRequest request) {
            return DescribeDbInstancesResponse.builder()
                .dbInstances(
                    DBInstance.builder()
                        .dbInstanceArn("arn:db")
                        .dbInstanceIdentifier("db1")
                        .engine("postgres")
                        .dbInstanceClass("db.t3.micro")
                        .dbInstanceStatus("stopped")
                        .multiAZ(true)
                        .allocatedStorage(20)
                        .storageType("gp3")
                        .build())
                .build();
          }

          @Override
          public String serviceName() {
            return "rds";
          }

          @Override
          public void close() {}
        });
    assertEquals(
        List.of(
            new RdsInstance(
                R,
                "arn:db",
                UntrustedText.of("db1"),
                "postgres",
                "db.t3.micro",
                "stopped",
                true,
                20,
                "gp3")),
        new RdsInstanceCollector().collect(clients, R));
  }

  @Test
  void eksClusters() {
    clients.eks.put(
        R,
        new EksClient() {
          @Override
          public ListClustersResponse listClusters(ListClustersRequest request) {
            return ListClustersResponse.builder().clusters("demo").build();
          }

          @Override
          public String serviceName() {
            return "eks";
          }

          @Override
          public void close() {}
        });
    assertEquals(
        List.of(new EksCluster(R, "demo", UntrustedText.of("demo"))),
        new EksClusterCollector().collect(clients, R));
  }

  @Test
  void sageMakerEndpointsCountInstancesAndNotebooks() {
    clients.sageMaker.put(
        R,
        new SageMakerClient() {
          @Override
          public ListEndpointsResponse listEndpoints(ListEndpointsRequest request) {
            return ListEndpointsResponse.builder()
                .endpoints(
                    EndpointSummary.builder()
                        .endpointName("ep")
                        .endpointArn("arn:ep")
                        .endpointStatus("InService")
                        .build(),
                    EndpointSummary.builder()
                        .endpointName("sl")
                        .endpointArn("arn:sl")
                        .endpointStatus("InService")
                        .build())
                .build();
          }

          @Override
          public DescribeEndpointResponse describeEndpoint(DescribeEndpointRequest request) {
            return "ep".equals(request.endpointName())
                ? DescribeEndpointResponse.builder()
                    .productionVariants(
                        ProductionVariantSummary.builder().currentInstanceCount(2).build(),
                        ProductionVariantSummary.builder().currentInstanceCount(1).build())
                    .build()
                : DescribeEndpointResponse.builder()
                    .productionVariants(ProductionVariantSummary.builder().build())
                    .build();
          }

          @Override
          public ListNotebookInstancesResponse listNotebookInstances(
              ListNotebookInstancesRequest request) {
            return ListNotebookInstancesResponse.builder()
                .notebookInstances(
                    NotebookInstanceSummary.builder()
                        .notebookInstanceName("nb")
                        .notebookInstanceArn("arn:nb")
                        .notebookInstanceStatus("InService")
                        .instanceType("ml.t3.medium")
                        .build())
                .build();
          }

          @Override
          public String serviceName() {
            return "sagemaker";
          }

          @Override
          public void close() {}
        });
    assertEquals(
        List.of(
            new SageMakerEndpoint(R, "arn:ep", UntrustedText.of("ep"), "InService", Optional.of(3)),
            new SageMakerEndpoint(
                R, "arn:sl", UntrustedText.of("sl"), "InService", Optional.empty())),
        new SageMakerEndpointCollector().collect(clients, R));
    assertEquals(
        List.of(
            new SageMakerNotebook(
                R, "arn:nb", UntrustedText.of("nb"), "InService", "ml.t3.medium")),
        new SageMakerNotebookCollector().collect(clients, R));
  }

  @Test
  void openSearchDomainsAndServerlessCollectionsAcrossPages() {
    clients.openSearch.put(
        R,
        new OpenSearchClient() {
          @Override
          public ListDomainNamesResponse listDomainNames(ListDomainNamesRequest request) {
            return ListDomainNamesResponse.builder()
                .domainNames(
                    DomainInfo.builder().domainName("search").engineType("OpenSearch").build())
                .build();
          }

          @Override
          public String serviceName() {
            return "es";
          }

          @Override
          public void close() {}
        });
    clients.openSearchServerless.put(
        R,
        new OpenSearchServerlessClient() {
          @Override
          public ListCollectionsResponse listCollections(ListCollectionsRequest request) {
            if (request.nextToken() == null) {
              return ListCollectionsResponse.builder()
                  .collectionSummaries(summary("c1"))
                  .nextToken("p2")
                  .build();
            }
            return ListCollectionsResponse.builder().collectionSummaries(summary("c2")).build();
          }

          @Override
          public String serviceName() {
            return "aoss";
          }

          @Override
          public void close() {}
        });
    assertEquals(
        List.of(new OpenSearchDomain(R, "search", UntrustedText.of("search"), "OpenSearch")),
        new OpenSearchDomainCollector().collect(clients, R));
    assertEquals(
        List.of(
            new OpenSearchCollection(R, "arn:c1", UntrustedText.of("c1"), "ACTIVE"),
            new OpenSearchCollection(R, "arn:c2", UntrustedText.of("c2"), "ACTIVE")),
        new OpenSearchCollectionCollector().collect(clients, R));
  }

  @Test
  void elastiCacheClusters() {
    clients.elastiCache.put(
        R,
        new ElastiCacheClient() {
          @Override
          public DescribeCacheClustersResponse describeCacheClusters(
              DescribeCacheClustersRequest request) {
            return DescribeCacheClustersResponse.builder()
                .cacheClusters(
                    CacheCluster.builder()
                        .arn("arn:cc")
                        .cacheClusterId("cache")
                        .engine("redis")
                        .cacheNodeType("cache.t3.micro")
                        .cacheClusterStatus("available")
                        .numCacheNodes(1)
                        .build())
                .build();
          }

          @Override
          public String serviceName() {
            return "elasticache";
          }

          @Override
          public void close() {}
        });
    assertEquals(
        List.of(
            new ElastiCacheCluster(
                R, "arn:cc", UntrustedText.of("cache"), "redis", "cache.t3.micro", "available", 1)),
        new ElastiCacheClusterCollector().collect(clients, R));
  }

  @Test
  void logGroupsWithAndWithoutRetention() {
    clients.logs.put(
        R,
        new CloudWatchLogsClient() {
          @Override
          public DescribeLogGroupsResponse describeLogGroups(DescribeLogGroupsRequest request) {
            return DescribeLogGroupsResponse.builder()
                .logGroups(
                    software.amazon.awssdk.services.cloudwatchlogs.model.LogGroup.builder()
                        .arn("arn:lg1")
                        .logGroupName("/aws/lambda/a")
                        .storedBytes(100L)
                        .build(),
                    software.amazon.awssdk.services.cloudwatchlogs.model.LogGroup.builder()
                        .arn("arn:lg2")
                        .logGroupName("/aws/lambda/b")
                        .retentionInDays(14)
                        .build())
                .build();
          }

          @Override
          public String serviceName() {
            return "logs";
          }

          @Override
          public void close() {}
        });
    assertEquals(
        List.of(
            new LogGroup(R, "arn:lg1", UntrustedText.of("/aws/lambda/a"), Optional.empty(), 100L),
            new LogGroup(R, "arn:lg2", UntrustedText.of("/aws/lambda/b"), Optional.of(14), 0L)),
        new LogGroupCollector().collect(clients, R));
  }

  private static CollectionSummary summary(String name) {
    return CollectionSummary.builder().name(name).arn("arn:" + name).status("ACTIVE").build();
  }

  /** An EC2 client whose unstubbed calls fail the test. */
  private abstract static class Ec2Stub implements Ec2Client {
    @Override
    public String serviceName() {
      return "ec2";
    }

    @Override
    public void close() {}
  }
}
