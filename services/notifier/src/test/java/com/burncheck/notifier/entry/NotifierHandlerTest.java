package com.burncheck.notifier.entry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class NotifierHandlerTest {

  @Test
  void saysItIsNotImplemented() {
    assertEquals(
        Map.of("status", "not_implemented"),
        new NotifierHandler().handleRequest(Map.of("anything", "at all"), null));
  }
}
