package com.burncheck.common.domain;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;
import java.util.UUID;

/**
 * Stable finding ids: a name-based UUIDv5 (RFC 9562) of {@code linkId|checkId|resourceKey}, so the
 * same resource failing the same check on the same link keeps its id, and its fix and snooze
 * status, across scans (docs/adr/0004).
 *
 * <p>{@code resourceKey} must be the full, raw resource identifier (an ARN, or {@code
 * region|type|id} where a resource has no ARN). Never pass display text such as {@link
 * com.burncheck.common.security.UntrustedText}: it is truncated, so two different resources could
 * share it.
 */
public final class FindingId {

  /** Namespace for BurnCheck finding ids. Never change it: every stored id depends on it. */
  static final UUID NAMESPACE = UUID.fromString("6f1c2b8e-4a5d-4e3b-9c71-0b9a3f6d2e10");

  private FindingId() {}

  public static UUID of(String linkId, String checkId, String resourceKey) {
    requireText(linkId, "linkId");
    requireText(checkId, "checkId");
    requireText(resourceKey, "resourceKey");
    return uuidV5(NAMESPACE, linkId + "|" + checkId + "|" + resourceKey);
  }

  static UUID uuidV5(UUID namespace, String name) {
    MessageDigest sha1;
    try {
      sha1 = MessageDigest.getInstance("SHA-1");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-1 is required by every Java runtime", e);
    }
    ByteBuffer ns = ByteBuffer.allocate(16);
    ns.putLong(namespace.getMostSignificantBits()).putLong(namespace.getLeastSignificantBits());
    sha1.update(ns.array());
    byte[] hash = sha1.digest(name.getBytes(StandardCharsets.UTF_8));
    hash[6] = (byte) ((hash[6] & 0x0f) | 0x50); // version 5
    hash[8] = (byte) ((hash[8] & 0x3f) | 0x80); // IETF variant
    ByteBuffer bytes = ByteBuffer.wrap(hash, 0, 16);
    return new UUID(bytes.getLong(), bytes.getLong());
  }

  private static void requireText(String value, String name) {
    Objects.requireNonNull(value, name);
    if (value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
  }
}
