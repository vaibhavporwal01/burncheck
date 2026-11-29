package com.burncheck.scanner.adapters.collectors;

import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.AccountPlan;
import com.burncheck.scanner.domain.inventory.Kinds;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import software.amazon.awssdk.services.freetier.model.CurrencyCode;
import software.amazon.awssdk.services.freetier.model.GetAccountPlanStateResponse;
import software.amazon.awssdk.services.freetier.model.MonetaryAmount;
import software.amazon.awssdk.services.freetier.model.ResourceNotFoundException;

/**
 * freetier:GetAccountPlanState. An account with no plan state (ResourceNotFound) is recorded as
 * plan NONE, not as a failure. Credits are kept only when reported in USD, as integer cents.
 */
public final class AccountPlanCollector implements Collector<AccountPlan> {

  @Override
  public ResourceKind<AccountPlan> kind() {
    return Kinds.ACCOUNT_PLAN;
  }

  @Override
  public List<AccountPlan> collect(AwsClients clients, String region) {
    GetAccountPlanStateResponse plan;
    try {
      plan = clients.freeTier().getAccountPlanState(r -> {});
    } catch (ResourceNotFoundException e) {
      return List.of(
          new AccountPlan(AccountPlan.NONE, Optional.empty(), Optional.empty(), Optional.empty()));
    }
    String type =
        plan.accountPlanTypeAsString() == null ? AccountPlan.NONE : plan.accountPlanTypeAsString();
    return List.of(
        new AccountPlan(
            type,
            Optional.ofNullable(plan.accountPlanStatusAsString()),
            usdCents(plan.accountPlanRemainingCredits()),
            Optional.ofNullable(plan.accountPlanExpirationDate())));
  }

  static Optional<Long> usdCents(MonetaryAmount amount) {
    if (amount == null || amount.amount() == null || amount.unit() != CurrencyCode.USD) {
      return Optional.empty();
    }
    return Optional.of(
        BigDecimal.valueOf(amount.amount())
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact());
  }
}
