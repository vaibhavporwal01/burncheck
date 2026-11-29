package com.burncheck.scanner.domain.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChecksTest {

  @Test
  void exactlyOneImplementationPerActiveRegistryEntryInRegistryOrder() {
    List<CheckDefinition> implemented = Checks.ALL.stream().map(Check::definition).toList();
    assertEquals(CheckRegistry.ACTIVE, implemented);
  }
}
