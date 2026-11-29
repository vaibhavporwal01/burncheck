package com.burncheck.scanner.adapters.collectors;

import java.util.List;
import software.amazon.awssdk.services.ec2.model.Tag;

/** The Name tag of an EC2 resource, or a fallback. Raw: callers wrap it in UntrustedText. */
final class Ec2Tags {

  private Ec2Tags() {}

  static String name(List<Tag> tags, String fallback) {
    return tags.stream()
        .filter(tag -> "Name".equals(tag.key()))
        .map(Tag::value)
        .findFirst()
        .orElse(fallback);
  }
}
