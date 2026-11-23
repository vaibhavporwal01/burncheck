package com.burncheck.common.money;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CentsRangeTest {

  @Test
  void acceptsAValidRange() {
    assertEquals(new CentsRange(5, 5), CentsRange.exactly(5));
  }

  @Test
  void rejectsNegativeOrInvertedRanges() {
    assertThrows(IllegalArgumentException.class, () -> new CentsRange(-1, 3));
    assertThrows(IllegalArgumentException.class, () -> new CentsRange(4, 3));
  }
}
