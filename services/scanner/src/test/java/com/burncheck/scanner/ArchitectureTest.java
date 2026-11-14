package com.burncheck.scanner;

import com.burncheck.common.arch.LayerRules;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

  @Test
  void layersPointInwardAndNoOtherServiceIsImported() {
    LayerRules.checkService("scanner");
  }
}
