package com.burncheck.store;

import com.burncheck.common.arch.LayerRules;
import org.junit.jupiter.api.Test;

class StoreArchitectureTest {

  @Test
  void storeDependsOnNoService() {
    LayerRules.storeIsIndependent().check(LayerRules.importProduction(LayerRules.STORE));
  }
}
