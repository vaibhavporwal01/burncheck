package com.burncheck.scanner.domain.pricing;

import java.util.Map;
import java.util.Objects;

/**
 * One on-demand price from the AWS Price List: the product's attributes, the unit as written there
 * ({@code Hrs}, {@code GB-Mo}, ...) and the USD amount as text, for the first price tier only.
 */
public record PriceProduct(Map<String, String> attributes, String unit, String usd) {

  public PriceProduct {
    attributes = Map.copyOf(attributes);
    Objects.requireNonNull(unit);
    Objects.requireNonNull(usd);
  }

  public String attribute(String name) {
    return attributes.getOrDefault(name, "");
  }

  /**
   * The usage type without its region prefix: {@code APS3-NatGateway-Hours} → {@code
   * NatGateway-Hours}.
   */
  public String usage() {
    return PriceCatalog.bareUsageType(attribute("usagetype"));
  }
}
