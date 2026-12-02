package com.burncheck.scanner.adapters.pricing;

import com.burncheck.scanner.application.port.PriceSource;
import com.burncheck.scanner.domain.pricing.PriceProduct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Real Price List products captured on 2026-12-02 (trimmed to attributes and on-demand terms),
 * served the way the Price List filters them: exact match on every filter and on regionCode.
 */
public final class PriceFixtures implements PriceSource {

  private static final List<String> FILES =
      List.of(
          "ec2",
          "ebs",
          "vpc",
          "elb",
          "rds",
          "elasticache",
          "sagemaker",
          "opensearch",
          "eks",
          "logs");

  private final List<PriceProduct> products = new ArrayList<>();

  public PriceFixtures() {
    for (String file : FILES) {
      try (InputStream in =
          PriceFixtures.class.getResourceAsStream("/pricing/" + file + ".jsonl")) {
        String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        for (String line : text.split("\n")) {
          if (!line.isBlank()) {
            PriceListPriceSource.parse(line).ifPresent(products::add);
          }
        }
      } catch (IOException e) {
        throw new IllegalStateException(e);
      }
    }
  }

  public int size() {
    return products.size();
  }

  @Override
  public List<PriceProduct> products(
      String serviceCode, String region, Map<String, String> filters) {
    return products.stream()
        .filter(p -> serviceCode.equals(p.attribute("servicecode")))
        .filter(p -> region.equals(p.attribute("regionCode")))
        .filter(p ->
            filters.entrySet().stream().allMatch(f -> f.getValue().equals(p.attribute(f.getKey()))))
        .toList();
  }
}
