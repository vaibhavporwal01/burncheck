package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;

/**
 * A load balancer (elasticloadbalancing:DescribeLoadBalancers, classic and v2).
 *
 * @param key the ARN (v2) or {@code <region>|elb|<name>} (classic, which has no ARN in the API)
 * @param type "classic", "application", "network" or "gateway"
 */
public record LoadBalancer(
    String region, String key, UntrustedText name, String type, String state) {}
