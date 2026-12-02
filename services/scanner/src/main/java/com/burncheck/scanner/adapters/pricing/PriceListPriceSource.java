package com.burncheck.scanner.adapters.pricing;

import com.burncheck.scanner.application.port.PriceSource;
import com.burncheck.scanner.domain.pricing.PriceProduct;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import software.amazon.awssdk.services.pricing.PricingClient;
import software.amazon.awssdk.services.pricing.model.Filter;
import software.amazon.awssdk.services.pricing.model.FilterType;

/**
 * {@code pricing:GetProducts} in our own account (public price data, never a student's account).
 * Each product is a JSON document; only its attributes and the first on-demand price tier are kept.
 */
public final class PriceListPriceSource implements PriceSource {

  private static final ObjectMapper JSON = new ObjectMapper();

  private final PricingClient pricing;

  public PriceListPriceSource(PricingClient pricing) {
    this.pricing = Objects.requireNonNull(pricing);
  }

  @Override
  public List<PriceProduct> products(
      String serviceCode, String region, Map<String, String> filters) {
    List<Filter> all = new ArrayList<>();
    all.add(term("regionCode", region));
    filters.forEach((field, value) -> all.add(term(field, value)));
    List<PriceProduct> products = new ArrayList<>();
    pricing
        .getProductsPaginator(r -> r.serviceCode(serviceCode).filters(all).maxResults(100))
        .priceList()
        .forEach(json -> parse(json).ifPresent(products::add));
    return products;
  }

  /** The first on-demand tier (beginRange 0) of one product, or empty if it has none. */
  static Optional<PriceProduct> parse(String json) {
    JsonNode product;
    try {
      product = JSON.readTree(json);
    } catch (IOException e) {
      throw new IllegalStateException("unreadable price list product");
    }
    Map<String, String> attributes = new HashMap<>();
    for (Map.Entry<String, JsonNode> field :
        product.path("product").path("attributes").properties()) {
      attributes.put(field.getKey(), field.getValue().asText());
    }
    // Queries filter on the product family, which sits beside the attributes in the document.
    JsonNode family = product.path("product").path("productFamily");
    if (family.isTextual()) {
      attributes.putIfAbsent("productFamily", family.asText());
    }
    for (JsonNode offer : product.path("terms").path("OnDemand")) {
      for (JsonNode dimension : offer.path("priceDimensions")) {
        String begin = dimension.path("beginRange").asText("0");
        JsonNode usd = dimension.path("pricePerUnit").path("USD");
        if (("0".equals(begin) || begin.isEmpty()) && usd.isTextual()) {
          return Optional.of(
              new PriceProduct(attributes, dimension.path("unit").asText(), usd.asText()));
        }
      }
    }
    return Optional.empty();
  }

  private static Filter term(String field, String value) {
    return Filter.builder().type(FilterType.TERM_MATCH).field(field).value(value).build();
  }
}
