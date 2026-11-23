package com.burncheck.scanner.adapters.collectors;

import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.AccountSummary;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.services.iam.model.SummaryKeyType;

/** iam:GetAccountSummary: root MFA and root access keys. */
public final class AccountSummaryCollector implements Collector<AccountSummary> {

  @Override
  public ResourceKind<AccountSummary> kind() {
    return Kinds.ACCOUNT_SUMMARY;
  }

  @Override
  public List<AccountSummary> collect(AwsClients clients, String region) {
    Map<SummaryKeyType, Integer> summary = clients.iam().getAccountSummary().summaryMap();
    return List.of(
        new AccountSummary(
            summary.getOrDefault(SummaryKeyType.ACCOUNT_MFA_ENABLED, 0) > 0,
            summary.getOrDefault(SummaryKeyType.ACCOUNT_ACCESS_KEYS_PRESENT, 0) > 0));
  }
}
