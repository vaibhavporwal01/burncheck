package com.burncheck.scanner.entry;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PricingWiringTest {

  @Test
  void pricesEveryCommercialRegionAndNoOtherPartition() {
    List<String> regions = PricingWiring.commercialRegions();
    assertTrue(regions.containsAll(List.of("ap-south-1", "us-east-1", "eu-west-1", "sa-east-1")));
    assertTrue(regions.size() >= 17, "at least the default-enabled regions: " + regions.size());
    assertFalse(regions.stream().anyMatch(r -> r.startsWith("cn-") || r.startsWith("us-gov-")));
    assertFalse(regions.stream().anyMatch(r -> r.startsWith("us-iso") || r.startsWith("eu-isoe")));
    assertFalse(regions.contains("aws-global"));
  }

  @Test
  void missingSettingsFailBeforeAnyClientIsBuilt() {
    assertThrows(IllegalStateException.class, () -> PricingWiring.build(Map.of()));
    assertThrows(
        IllegalStateException.class,
        () -> PricingWiring.build(Map.of(PricingWiring.REFERENCE_TABLE, "t")));
  }
}
