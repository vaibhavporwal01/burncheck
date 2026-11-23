package com.burncheck.scanner.adapters.aws;

import com.burncheck.scanner.application.port.KillSwitch;
import com.burncheck.scanner.application.port.RetryableScanException;
import java.util.Objects;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.ssm.SsmClient;

/**
 * Reads the soft kill switch, a plain String SSM parameter. Only the exact value "off" allows a
 * scan; any other value blocks it, and a failed read fails closed and is retried.
 */
public final class SsmKillSwitch implements KillSwitch {

  static final String OFF = "off";

  private final SsmClient ssm;
  private final String parameterName;

  public SsmKillSwitch(SsmClient ssm, String parameterName) {
    this.ssm = Objects.requireNonNull(ssm);
    this.parameterName = Objects.requireNonNull(parameterName);
  }

  @Override
  public boolean scanningAllowed() {
    try {
      String value = ssm.getParameter(r -> r.name(parameterName)).parameter().value();
      return OFF.equals(value);
    } catch (SdkException e) {
      throw new RetryableScanException(
          "kill switch unreadable (" + e.getClass().getSimpleName() + ")", e);
    }
  }
}
