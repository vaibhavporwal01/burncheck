package com.burncheck.scanner.domain.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.scanner.domain.CoverageGap;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.Trail;
import java.util.List;
import org.junit.jupiter.api.Test;

class CloudTrailOffCheckTest {

  private final CloudTrailOffCheck check = new CloudTrailOffCheck();

  @Test
  void flagsAnAccountWithNoTrails() {
    assertEquals(
        1, check.evaluate(Fixtures.inventory().add(Kinds.TRAILS, List.of()).build()).size());
  }

  @Test
  void flagsAnAccountWhoseTrailsAreAllStopped() {
    assertEquals(
        1,
        check
            .evaluate(
                Fixtures.inventory()
                    .add(Kinds.TRAILS, List.of(new Trail("arn:t1", "ap-south-1", true, false)))
                    .build())
            .size());
  }

  @Test
  void passesWhenAnyTrailIsLogging() {
    assertTrue(
        check
            .evaluate(
                Fixtures.inventory()
                    .add(
                        Kinds.TRAILS,
                        List.of(
                            new Trail("arn:t1", "ap-south-1", false, false),
                            new Trail("arn:t2", "us-east-1", true, true)))
                    .build())
            .isEmpty());
  }

  @Test
  void saysNothingWhenTrailsCouldNotBeRead() {
    assertTrue(
        check
            .evaluate(
                Fixtures.inventory()
                    .gap(
                        new CoverageGap(
                            CoverageGap.GLOBAL, "cloudtrail", CoverageGap.Reason.ACCESS_DENIED))
                    .build())
            .isEmpty());
  }

  @Test
  void fixPlaceholdersResolve() {
    FixPlaceholders.assertResolvable(
        new CloudTrailOffCheck()
            .evaluate(Fixtures.inventory().add(Kinds.TRAILS, List.of()).build()));
  }
}
