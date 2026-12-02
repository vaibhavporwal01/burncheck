package com.burncheck.common.money;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class UnitPriceTest {

  @Test
  void parsesPriceListAmountsExactly() {
    assertEquals(11_600_000, UnitPrice.ofUsd("0.0116000000").nanoUsd());
    assertEquals(45_000_000, UnitPrice.ofUsd("0.045").nanoUsd());
    assertEquals(0, UnitPrice.ofUsd("0.0000000000").nanoUsd());
    assertEquals(3_060_000_000L, UnitPrice.ofUsd("3.06").nanoUsd());
  }

  @Test
  void aTenthDecimalRoundsHalfUp() {
    assertEquals(1, UnitPrice.ofUsd("0.0000000005").nanoUsd());
    assertEquals(0, UnitPrice.ofUsd("0.0000000004").nanoUsd());
  }

  @Test
  void refusesNegativeOrNonNumericPrices() {
    assertThrows(IllegalArgumentException.class, () -> UnitPrice.ofUsd("-0.01"));
    assertThrows(NumberFormatException.class, () -> UnitPrice.ofUsd("free"));
  }

  @Test
  void monthlyUsesSevenHundredThirtyHours() {
    // t3.micro in ap-south-1 at $0.0112/h: 0.0112 * 730 = $8.176 -> 818 cents.
    assertEquals(818, UnitPrice.ofUsd("0.0112").monthlyCentsPerHour(1));
    // A NAT gateway at $0.056/h: $40.88.
    assertEquals(4088, UnitPrice.ofUsd("0.056").monthlyCentsPerHour(1));
    // Three nodes are three times the nano amount, rounded once.
    assertEquals(2453, UnitPrice.ofUsd("0.0112").monthlyCentsPerHour(3));
  }

  @Test
  void centsRoundHalfUpOnce() {
    assertEquals(0, UnitPrice.cents(4_999_999));
    assertEquals(1, UnitPrice.cents(5_000_000));
    assertEquals(1, UnitPrice.cents(10_000_000));
    assertEquals(2, UnitPrice.cents(15_000_000));
    assertThrows(IllegalArgumentException.class, () -> UnitPrice.cents(-1));
  }
}
