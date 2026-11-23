package com.burncheck.scanner.adapters.collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.burncheck.scanner.adapters.aws.StubClients;
import com.burncheck.scanner.domain.inventory.AccountSummary;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.iam.IamClient;
import software.amazon.awssdk.services.iam.model.GetAccountSummaryRequest;
import software.amazon.awssdk.services.iam.model.GetAccountSummaryResponse;
import software.amazon.awssdk.services.iam.model.SummaryKeyType;

class AccountSummaryCollectorTest {

  @Test
  void readsRootMfaAndRootKeys() {
    assertEquals(
        List.of(new AccountSummary(false, true)),
        collect(
            Map.of(
                SummaryKeyType.ACCOUNT_MFA_ENABLED,
                0,
                SummaryKeyType.ACCOUNT_ACCESS_KEYS_PRESENT,
                1)));
    assertEquals(
        List.of(new AccountSummary(true, false)),
        collect(Map.of(SummaryKeyType.ACCOUNT_MFA_ENABLED, 1)));
  }

  private static List<AccountSummary> collect(Map<SummaryKeyType, Integer> summary) {
    StubClients clients = new StubClients();
    clients.iam =
        new IamClient() {
          @Override
          public GetAccountSummaryResponse getAccountSummary(GetAccountSummaryRequest request) {
            return GetAccountSummaryResponse.builder().summaryMap(summary).build();
          }

          @Override
          public String serviceName() {
            return "iam";
          }

          @Override
          public void close() {}
        };
    return new AccountSummaryCollector().collect(clients, "us-east-1");
  }
}
