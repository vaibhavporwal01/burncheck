package com.burncheck.scanner.adapters.collectors;

import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import com.burncheck.scanner.domain.inventory.SageMakerNotebook;
import java.util.List;

/** sagemaker:ListNotebookInstances in one region. */
public final class SageMakerNotebookCollector implements Collector<SageMakerNotebook> {

  @Override
  public ResourceKind<SageMakerNotebook> kind() {
    return Kinds.SAGEMAKER_NOTEBOOKS;
  }

  @Override
  public List<SageMakerNotebook> collect(AwsClients clients, String region) {
    return clients
        .sageMaker(region)
        .listNotebookInstancesPaginator(r -> r.maxResults(100))
        .notebookInstances()
        .stream()
        .map(n ->
            new SageMakerNotebook(
                region,
                n.notebookInstanceArn(),
                UntrustedText.of(n.notebookInstanceName()),
                n.notebookInstanceStatusAsString(),
                n.instanceTypeAsString()))
        .toList();
  }
}
