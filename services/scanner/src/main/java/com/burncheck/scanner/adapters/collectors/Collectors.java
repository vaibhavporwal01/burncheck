package com.burncheck.scanner.adapters.collectors;

import java.util.List;

/** Every collector, split by how often it runs. */
public final class Collectors {

  /** Run once per scan, in the control region. */
  public static final List<Collector<?>> GLOBAL =
      List.of(new AccountSummaryCollector(), new TrailCollector());

  /** Run once per enabled region. */
  public static final List<Collector<?>> REGIONAL = List.of(new Ec2InstanceCollector());

  private Collectors() {}
}
