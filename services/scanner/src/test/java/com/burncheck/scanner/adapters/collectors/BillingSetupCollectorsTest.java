package com.burncheck.scanner.adapters.collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.burncheck.scanner.adapters.aws.StubClients;
import com.burncheck.scanner.domain.inventory.AccountPlan;
import com.burncheck.scanner.domain.inventory.Budget;
import com.burncheck.scanner.domain.inventory.MetricAlarm;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.budgets.BudgetsClient;
import software.amazon.awssdk.services.budgets.model.DescribeBudgetsRequest;
import software.amazon.awssdk.services.budgets.model.DescribeBudgetsResponse;
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.cloudwatch.model.DescribeAlarmsRequest;
import software.amazon.awssdk.services.cloudwatch.model.DescribeAlarmsResponse;
import software.amazon.awssdk.services.cloudwatch.model.Metric;
import software.amazon.awssdk.services.cloudwatch.model.MetricDataQuery;
import software.amazon.awssdk.services.cloudwatch.model.MetricStat;
import software.amazon.awssdk.services.freetier.FreeTierClient;
import software.amazon.awssdk.services.freetier.model.GetAccountPlanStateRequest;
import software.amazon.awssdk.services.freetier.model.GetAccountPlanStateResponse;
import software.amazon.awssdk.services.freetier.model.MonetaryAmount;
import software.amazon.awssdk.services.freetier.model.ResourceNotFoundException;

class BillingSetupCollectorsTest {

  private static final Instant EXPIRES = Instant.parse("2027-03-01T00:00:00Z");

  @Test
  void budgetsAreListedForTheScannedAccount() {
    StubClients clients = new StubClients();
    clients.budgets =
        new BudgetsClient() {
          @Override
          public DescribeBudgetsResponse describeBudgets(DescribeBudgetsRequest request) {
            assertEquals(StubClients.ACCOUNT, request.accountId());
            return DescribeBudgetsResponse.builder()
                .budgets(
                    software.amazon.awssdk.services.budgets.model.Budget.builder()
                        .budgetName("monthly")
                        .build())
                .build();
          }

          @Override
          public String serviceName() {
            return "budgets";
          }

          @Override
          public void close() {}
        };
    assertEquals(
        List.of(new Budget("monthly")), new BudgetCollector().collect(clients, "us-east-1"));
  }

  @Test
  void alarmsRecordPlainAndMetricMathMetrics() {
    StubClients clients = new StubClients();
    clients.cloudWatch.put(
        "us-east-1",
        new CloudWatchClient() {
          @Override
          public DescribeAlarmsResponse describeAlarms(DescribeAlarmsRequest request) {
            return DescribeAlarmsResponse.builder()
                .metricAlarms(
                    software.amazon.awssdk.services.cloudwatch.model.MetricAlarm.builder()
                        .alarmName("plain")
                        .namespace("AWS/Billing")
                        .metricName("EstimatedCharges")
                        .build(),
                    software.amazon.awssdk.services.cloudwatch.model.MetricAlarm.builder()
                        .alarmName("math")
                        .metrics(
                            MetricDataQuery.builder()
                                .id("m1")
                                .metricStat(
                                    MetricStat.builder()
                                        .metric(
                                            Metric.builder()
                                                .namespace("AWS/EC2")
                                                .metricName("CPUUtilization")
                                                .build())
                                        .build())
                                .build(),
                            MetricDataQuery.builder().id("e1").expression("m1*2").build())
                        .build())
                .build();
          }

          @Override
          public String serviceName() {
            return "cloudwatch";
          }

          @Override
          public void close() {}
        });

    assertEquals(
        List.of(
            new MetricAlarm("plain", Set.of("AWS/Billing|EstimatedCharges")),
            new MetricAlarm("math", Set.of("AWS/EC2|CPUUtilization"))),
        new BillingRegionAlarmCollector().collect(clients, "ap-south-1"));
  }

  @Test
  void freePlanCreditsBecomeExactCents() {
    StubClients clients = new StubClients();
    clients.freeTier =
        plan(
            GetAccountPlanStateResponse.builder()
                .accountPlanType("FREE")
                .accountPlanStatus("ACTIVE")
                .accountPlanRemainingCredits(
                    MonetaryAmount.builder().amount(87.35).unit("USD").build())
                .accountPlanExpirationDate(EXPIRES)
                .build());
    assertEquals(
        List.of(
            new AccountPlan(
                "FREE", Optional.of("ACTIVE"), Optional.of(8735L), Optional.of(EXPIRES))),
        new AccountPlanCollector().collect(clients, "us-east-1"));
  }

  @Test
  void anAccountWithNoPlanStateIsPlanNone() {
    StubClients clients = new StubClients();
    clients.freeTier =
        new FreeTierClient() {
          @Override
          public GetAccountPlanStateResponse getAccountPlanState(
              GetAccountPlanStateRequest request) {
            throw ResourceNotFoundException.builder().message("no plan").build();
          }

          @Override
          public String serviceName() {
            return "freetier";
          }

          @Override
          public void close() {}
        };
    assertEquals(
        List.of(
            new AccountPlan(
                AccountPlan.NONE, Optional.empty(), Optional.empty(), Optional.empty())),
        new AccountPlanCollector().collect(clients, "us-east-1"));
  }

  @Test
  void creditsInAnotherCurrencyAreNotGuessed() {
    assertEquals(
        Optional.empty(),
        AccountPlanCollector.usdCents(MonetaryAmount.builder().amount(5.0).unit("EUR").build()));
    assertEquals(Optional.empty(), AccountPlanCollector.usdCents(null));
  }

  private static FreeTierClient plan(GetAccountPlanStateResponse response) {
    return new FreeTierClient() {
      @Override
      public GetAccountPlanStateResponse getAccountPlanState(GetAccountPlanStateRequest request) {
        return response;
      }

      @Override
      public String serviceName() {
        return "freetier";
      }

      @Override
      public void close() {}
    };
  }
}
