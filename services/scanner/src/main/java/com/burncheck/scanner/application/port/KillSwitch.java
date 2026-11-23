package com.burncheck.scanner.application.port;

/** The soft kill switch (SPEC "Scanner role"): an SSM parameter read before every AssumeRole. */
public interface KillSwitch {

  /**
   * @return true only when the switch reads exactly "off"
   * @throws RetryableScanException when the switch cannot be read (fail closed, retry later)
   */
  boolean scanningAllowed();
}
