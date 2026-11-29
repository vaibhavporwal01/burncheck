package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;

/** A SageMaker notebook instance (sagemaker:ListNotebookInstances). */
public record SageMakerNotebook(
    String region, String arn, UntrustedText name, String status, String instanceType) {}
