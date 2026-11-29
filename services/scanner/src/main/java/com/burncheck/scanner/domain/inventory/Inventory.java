package com.burncheck.scanner.domain.inventory;

import com.burncheck.scanner.domain.CoverageGap;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Everything the collectors read from one account in one scan, plus what they could not read.
 * Checks read from here and never call AWS.
 *
 * <p>A kind is "collected" once any region read it successfully. A check whose data was not
 * collected at all reports nothing, so a failure to read never turns into a false "all clear" or a
 * false alarm; the gap is reported instead.
 */
public final class Inventory {

  private final String accountId;
  private final List<String> regions;
  private final Instant readAt;
  private final Map<ResourceKind<?>, List<Object>> items;
  private final Set<ResourceKind<?>> collected;
  private final List<CoverageGap> gaps;

  private Inventory(Builder builder) {
    this.accountId = builder.accountId;
    this.regions = List.copyOf(builder.regions);
    this.readAt = builder.readAt;
    Map<ResourceKind<?>, List<Object>> copy = new HashMap<>();
    builder.items.forEach((kind, list) -> copy.put(kind, List.copyOf(list)));
    this.items = Map.copyOf(copy);
    this.collected = Set.copyOf(builder.collected);
    this.gaps = List.copyOf(builder.gaps);
  }

  /**
   * @param readAt when the account was read; checks that depend on age (old keys, old snapshots,
   *     plan expiry) measure from here, so they stay pure and testable
   */
  public static Builder builder(String accountId, List<String> regions, Instant readAt) {
    return new Builder(accountId, regions, readAt);
  }

  public String accountId() {
    return accountId;
  }

  /** When the account was read. */
  public Instant readAt() {
    return readAt;
  }

  /** The enabled regions this scan covered. */
  public List<String> regions() {
    return regions;
  }

  /** Every item of {@code kind} from every region that read it. */
  public <T> List<T> all(ResourceKind<T> kind) {
    return items.getOrDefault(kind, List.of()).stream().map(kind.type()::cast).toList();
  }

  /** True when at least one read of {@code kind} succeeded. */
  public boolean wasCollected(ResourceKind<?> kind) {
    return collected.contains(kind);
  }

  public List<CoverageGap> gaps() {
    return gaps;
  }

  /** Collectors run in parallel, so every method is synchronized. */
  public static final class Builder {
    private final String accountId;
    private final List<String> regions;
    private final Instant readAt;
    private final Map<ResourceKind<?>, List<Object>> items = new HashMap<>();
    private final Set<ResourceKind<?>> collected = new HashSet<>();
    private final List<CoverageGap> gaps = new ArrayList<>();

    private Builder(String accountId, List<String> regions, Instant readAt) {
      this.accountId = Objects.requireNonNull(accountId);
      this.regions = List.copyOf(regions);
      this.readAt = Objects.requireNonNull(readAt);
    }

    public synchronized <T> Builder add(ResourceKind<T> kind, List<? extends T> found) {
      items.computeIfAbsent(kind, k -> new ArrayList<>()).addAll(found);
      collected.add(kind);
      return this;
    }

    public synchronized Builder gap(CoverageGap gap) {
      gaps.add(gap);
      return this;
    }

    public synchronized Inventory build() {
      return new Inventory(this);
    }
  }
}
