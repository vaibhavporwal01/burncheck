package com.burncheck.scanner.application.port;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReadTimingsTest {

  @Test
  void slowestListsServicesBySummedTimeThenName() {
    ReadTimings timings =
        new ReadTimings(
            Duration.ofMillis(40),
            Map.of(
                "ec2", Duration.ofMillis(9000),
                "rds", Duration.ofMillis(3000),
                "eks", Duration.ofMillis(3000),
                "iam", Duration.ofMillis(200)));

    assertEquals("ec2:9000ms,eks:3000ms,rds:3000ms", timings.slowest(3));
    assertEquals("", ReadTimings.NONE.slowest(3));
  }
}
