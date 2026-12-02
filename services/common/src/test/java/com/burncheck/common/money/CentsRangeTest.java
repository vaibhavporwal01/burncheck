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

  @Test
  void addsAndMultipliesBothEnds() {
    assertEquals(new CentsRange(5, 12), new CentsRange(2, 5).plus(new CentsRange(3, 7)));
    assertEquals(new CentsRange(6, 15), new CentsRange(2, 5).times(3));
    assertEquals(CentsRange.ZERO, new CentsRange(2, 5).times(0));
    assertThrows(IllegalArgumentException.class, () -> CentsRange.ZERO.times(-1));
    assertThrows(
        ArithmeticException.class,
        () -> CentsRange.exactly(Long.MAX_VALUE).plus(CentsRange.exactly(1)));
  }

  @Test
  void exactWhenBothEndsMatch() {
    assertEquals(true, CentsRange.exactly(3).exact());
    assertEquals(false, new CentsRange(3, 4).exact());
  }
}
