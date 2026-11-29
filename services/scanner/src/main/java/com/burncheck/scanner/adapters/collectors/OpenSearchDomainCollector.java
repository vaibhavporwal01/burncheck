package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.OpenSearchDomain;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;

/** es:ListDomainNames in one region (names and engine only). */
public final class OpenSearchDomainCollector implements Collector<OpenSearchDomain> {

  @Override
  public ResourceKind<OpenSearchDomain> kind() {
    return Kinds.OPENSEARCH_DOMAINS;
  }

  @Override
  public List<OpenSearchDomain> collect(AwsClients clients, String region) {
    return clients.openSearch(region).listDomainNames(r -> {}).domainNames().stream()
        .map(d ->
            new OpenSearchDomain(
                region, d.domainName(), UntrustedText.of(d.domainName()), d.engineTypeAsString()))
        .toList();
  }
}
