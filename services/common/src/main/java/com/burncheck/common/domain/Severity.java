package com.burncheck.common.domain;

/** How urgent a finding is. The weight feeds the account score; higher is worse. */
public enum Severity {
  CRITICAL(10),
  HIGH(5),
  MEDIUM(2),
  LOW(1);

  private final int weight;

  Severity(int weight) {
    this.weight = weight;
  }

  public int weight() {
    return weight;
  }
}
