package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.OpenSearchCollection;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.ArrayList;
import java.util.List;
import software.amazon.awssdk.services.opensearchserverless.model.ListCollectionsResponse;

/** aoss:ListCollections in one region. */
public final class OpenSearchCollectionCollector implements Collector<OpenSearchCollection> {

  @Override
  public ResourceKind<OpenSearchCollection> kind() {
    return Kinds.OPENSEARCH_COLLECTIONS;
  }

  @Override
  public List<OpenSearchCollection> collect(AwsClients clients, String region) {
    // The paginator has no flattening accessor for this API, so walk the pages.
    List<OpenSearchCollection> collections = new ArrayList<>();
    for (ListCollectionsResponse page :
        clients.openSearchServerless(region).listCollectionsPaginator(r -> {})) {
      page.collectionSummaries()
          .forEach(c ->
              collections.add(
                  new OpenSearchCollection(
                      region, c.arn(), UntrustedText.of(c.name()), c.statusAsString())));
    }
    return collections;
  }
}
