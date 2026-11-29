package com.burncheck.scanner.domain.inventory;

import com.burncheck.common.security.UntrustedText;

/** A NAT gateway (ec2:DescribeNatGateways). */
public record NatGateway(String region, String natGatewayId, UntrustedText name, String state) {}
