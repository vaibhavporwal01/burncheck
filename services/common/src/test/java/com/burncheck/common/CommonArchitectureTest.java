package com.burncheck.common;

import com.burncheck.common.arch.LayerRules;
import org.junit.jupiter.api.Test;

class CommonArchitectureTest {

  @Test
  void commonDependsOnNoServiceAndNoFramework() {
    LayerRules.commonIsIndependent().check(LayerRules.importProduction(LayerRules.COMMON));
  }
}
