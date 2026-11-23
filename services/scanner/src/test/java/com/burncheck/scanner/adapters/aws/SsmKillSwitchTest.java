package com.burncheck.scanner.adapters.aws;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.scanner.application.port.RetryableScanException;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetParameterRequest;
import software.amazon.awssdk.services.ssm.model.GetParameterResponse;
import software.amazon.awssdk.services.ssm.model.Parameter;

class SsmKillSwitchTest {

  private String value;
  private RuntimeException failure;
  private String requestedName;

  private final SsmClient ssm =
      new SsmClient() {
        @Override
        public GetParameterResponse getParameter(GetParameterRequest request) {
          requestedName = request.name();
          if (failure != null) {
            throw failure;
          }
          return GetParameterResponse.builder()
              .parameter(Parameter.builder().value(value).build())
              .build();
        }

        @Override
        public String serviceName() {
          return "ssm";
        }

        @Override
        public void close() {}
      };

  private final SsmKillSwitch killSwitch =
      new SsmKillSwitch(ssm, "/burncheck/dev/kill-switch/scanner");

  @Test
  void onlyExactlyOffAllowsScanning() {
    value = "off";
    assertTrue(killSwitch.scanningAllowed());
    assertEquals("/burncheck/dev/kill-switch/scanner", requestedName);

    for (String other : new String[] {"on", "OFF", "off ", "", "anything"}) {
      value = other;
      assertFalse(killSwitch.scanningAllowed(), other);
    }
  }

  @Test
  void anUnreadableSwitchFailsClosedAsRetryable() {
    failure = StubClients.error(400, "ThrottlingException");
    assertThrows(RetryableScanException.class, killSwitch::scanningAllowed);
    failure = StubClients.error(400, "ParameterNotFound");
    assertThrows(RetryableScanException.class, killSwitch::scanningAllowed);
  }
}
