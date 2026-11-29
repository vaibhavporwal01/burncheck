package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.common.checks.CheckRegistry;
import com.burncheck.common.security.UntrustedText;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.AccountPublicAccessBlock;
import com.burncheck.scanner.domain.inventory.Inventory;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.PublicAccessBlock;
import com.burncheck.scanner.domain.inventory.S3Bucket;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A bucket whose policy AWS evaluates as public, with neither the account-level nor the
 * bucket-level Block Public Access restricting public buckets. Public access granted only through
 * ACLs is not checked (coverage note s3-acl-not-checked).
 */
public final class S3PublicCheck implements Check {

  @Override
  public CheckDefinition definition() {
    return CheckRegistry.S3_PUBLIC;
  }

  @Override
  public List<Finding> evaluate(Inventory inventory) {
    // Without the account-level block we cannot rule it out, so a bucket is judged on its own.
    boolean accountRestricts =
        inventory.all(Kinds.ACCOUNT_PUBLIC_ACCESS_BLOCK).stream()
            .map(AccountPublicAccessBlock::block)
            .flatMap(Optional::stream)
            .anyMatch(PublicAccessBlock::restrictPublicBuckets);
    if (accountRestricts) {
      return List.of();
    }
    return inventory.all(Kinds.S3_BUCKETS).stream()
        .filter(S3Bucket::policyIsPublic)
        .filter(b -> b.publicAccessBlock().map(pab -> !pab.restrictPublicBuckets()).orElse(true))
        .map(this::finding)
        .toList();
  }

  private Finding finding(S3Bucket bucket) {
    Map<String, String> evidence = new LinkedHashMap<>();
    evidence.put("policyIsPublic", "true");
    evidence.put("bucketBlockSet", Boolean.toString(bucket.publicAccessBlock().isPresent()));
    return Findings.of(
        definition(),
        "arn:aws:s3:::" + bucket.name(),
        bucket.region(),
        UntrustedText.of(bucket.name()),
        evidence);
  }
}
