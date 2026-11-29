package com.burncheck.scanner.domain.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Kinds;
import java.util.List;
import org.junit.jupiter.api.Test;

class Ec2RunningCheckTest {

  private final Ec2RunningCheck check = new Ec2RunningCheck();

  @Test
  void flagsRunningInstancesInEveryRegionOnly() {
    List<Finding> findings =
        check.evaluate(
            Fixtures.inventory()
                .add(
                    Kinds.EC2_INSTANCES,
                    List.of(
                        Fixtures.ec2("ap-south-1", "i-1", "running"),
                        Fixtures.ec2("ap-south-1", "i-2", "stopped")))
                .add(Kinds.EC2_INSTANCES, List.of(Fixtures.ec2("us-east-1", "i-3", "running")))
                .build());

    assertEquals(2, findings.size());
    FixPlaceholders.assertResolvable(findings);
    Finding first = findings.get(0);
    assertEquals("arn:aws:ec2:ap-south-1:111122223333:instance/i-1", first.resourceKey());
    assertEquals("ap-south-1", first.region());
    assertEquals("t3.micro", first.evidence().get("instanceType"));
    assertEquals("name-of-i-1", first.displayName().value());
    assertEquals("us-east-1", findings.get(1).region());
  }

  @Test
  void sameInstanceKeepsItsFindingIdAcrossScans() {
    Finding once =
        check
            .evaluate(
                Fixtures.inventory()
                    .add(Kinds.EC2_INSTANCES, List.of(Fixtures.ec2("ap-south-1", "i-1", "running")))
                    .build())
            .get(0);
    Finding again =
        check
            .evaluate(
                Fixtures.inventory()
                    .add(Kinds.EC2_INSTANCES, List.of(Fixtures.ec2("ap-south-1", "i-1", "running")))
                    .build())
            .get(0);
    assertEquals(once.id("link-1"), again.id("link-1"));
  }

  @Test
  void noInstancesNoFindings() {
    assertTrue(check.evaluate(Fixtures.inventory().build()).isEmpty());
  }
}
