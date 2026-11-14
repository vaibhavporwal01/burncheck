package com.burncheck.ai.entry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AiHandlerTest {

  @Test
  void saysItIsNotImplemented() {
    assertEquals(
        Map.of("status", "not_implemented"),
        new AiHandler().handleRequest(Map.of("anything", "at all"), null));
  }
}
