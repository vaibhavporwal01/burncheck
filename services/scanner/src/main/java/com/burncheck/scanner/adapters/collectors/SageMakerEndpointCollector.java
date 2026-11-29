package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import com.burncheck.scanner.domain.inventory.SageMakerEndpoint;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import software.amazon.awssdk.services.sagemaker.SageMakerClient;
import software.amazon.awssdk.services.sagemaker.model.EndpointSummary;
import software.amazon.awssdk.services.sagemaker.model.ProductionVariantSummary;

/** sagemaker:ListEndpoints, then DescribeEndpoint for each one's instance count. */
public final class SageMakerEndpointCollector implements Collector<SageMakerEndpoint> {

  @Override
  public ResourceKind<SageMakerEndpoint> kind() {
    return Kinds.SAGEMAKER_ENDPOINTS;
  }

  @Override
  public List<SageMakerEndpoint> collect(AwsClients clients, String region) {
    SageMakerClient sm = clients.sageMaker(region);
    List<SageMakerEndpoint> endpoints = new ArrayList<>();
    for (EndpointSummary e : sm.listEndpointsPaginator(r -> r.maxResults(100)).endpoints()) {
      List<ProductionVariantSummary> variants =
          sm.describeEndpoint(r -> r.endpointName(e.endpointName())).productionVariants();
      Optional<Integer> count =
          variants.stream().anyMatch(v -> v.currentInstanceCount() != null)
              ? Optional.of(
                  variants.stream()
                      .mapToInt(
                          v -> v.currentInstanceCount() == null ? 0 : v.currentInstanceCount())
                      .sum())
              : Optional.empty();
      endpoints.add(
          new SageMakerEndpoint(
              region,
              e.endpointArn(),
              UntrustedText.of(e.endpointName()),
              e.endpointStatusAsString(),
              count));
    }
    return endpoints;
  }
}
