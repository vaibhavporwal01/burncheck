package com.burncheck.scanner.adapters.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.scanner.domain.pricing.PriceProduct;
import org.junit.jupiter.api.Test;

class PriceListPriceSourceTest {

  @Test
  void keepsAttributesFamilyAndTheFirstOnDemandTier() {
    String json =
        """
        {"product":{"productFamily":"NAT Gateway","attributes":{"usagetype":"APS3-NatGateway-Bytes",
         "regionCode":"ap-south-1"}},
         "terms":{"OnDemand":{"A.B":{"priceDimensions":{
           "A.B.2":{"unit":"GB","beginRange":"10240","pricePerUnit":{"USD":"0.0400000000"}},
           "A.B.1":{"unit":"GB","beginRange":"0","pricePerUnit":{"USD":"0.0560000000"}}}}}}}
        """;

    PriceProduct product = PriceListPriceSource.parse(json).orElseThrow();

    assertEquals("GB", product.unit());
    assertEquals("0.0560000000", product.usd());
    assertEquals("NAT Gateway", product.attribute("productFamily"));
    assertEquals("NatGateway-Bytes", product.usage());
  }

  @Test
  void aProductWithoutOnDemandTermsIsSkipped() {
    assertTrue(
        PriceListPriceSource.parse("{\"product\":{\"attributes\":{}},\"terms\":{\"Reserved\":{}}}")
            .isEmpty());
  }

  @Test
  void unreadableJsonFailsWithoutQuotingIt() {
    IllegalStateException e =
        assertThrows(IllegalStateException.class, () -> PriceListPriceSource.parse("{nope"));
    assertEquals("unreadable price list product", e.getMessage());
  }

  @Test
  void theFixturesAllParse() {
    assertEquals(80, new PriceFixtures().size());
  }
}
