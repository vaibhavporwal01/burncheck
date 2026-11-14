package com.burncheck.notifier;

import com.burncheck.common.arch.LayerRules;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

  @Test
  void layersPointInwardAndNoOtherServiceIsImported() {
    LayerRules.checkService("notifier");
  }
}
