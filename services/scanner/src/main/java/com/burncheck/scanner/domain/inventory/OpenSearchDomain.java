package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;

/** An OpenSearch Service domain (es:ListDomainNames gives the name and engine only). */
public record OpenSearchDomain(
    String region, String domainName, UntrustedText name, String engineType) {}
