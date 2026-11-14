package com.burncheck.infra.stacks;

import com.burncheck.infra.StageConfig;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.services.budgets.CfnBudget;
import software.amazon.awscdk.services.iam.Effect;
import software.amazon.awscdk.services.iam.PolicyStatement;
import software.amazon.awscdk.services.iam.ServicePrincipal;
import software.amazon.awscdk.services.sns.Topic;
import software.constructs.Construct;

/**
 * Cost guardrails and the alerts channel.
 *
 * <p>The alerts topic has no subscription in code, so no email address is committed. Subscribe by
 * hand once after the first deploy (docs/NOTES.md).
 */
public final class OpsStack extends Stack {

  /**
   * Percent of the monthly budget at which an alert is sent (SPEC "Costs and budget guardrails").
   */
  static final List<Integer> BUDGET_ALERT_PERCENTAGES = List.of(50, 80, 100);

  private final Topic alertsTopic;

  public OpsStack(Construct scope, String id, StackProps props, StageConfig config) {
    super(scope, id, props);

    this.alertsTopic =
        Topic.Builder.create(this, "Alerts")
            .topicName(config.name("alerts"))
            .displayName("BurnCheck " + config.stage() + " alerts")
            .enforceSsl(true)
            .build();

    // Only AWS Budgets and CloudWatch alarms from this account may publish.
    for (String service : List.of("budgets.amazonaws.com", "cloudwatch.amazonaws.com")) {
      alertsTopic.addToResourcePolicy(
          PolicyStatement.Builder.create()
              .effect(Effect.ALLOW)
              .principals(List.of(new ServicePrincipal(service)))
              .actions(List.of("sns:Publish"))
              .resources(List.of(alertsTopic.getTopicArn()))
              .conditions(Map.of("StringEquals", Map.of("aws:SourceAccount", getAccount())))
              .build());
    }

    CfnBudget.SubscriberProperty toAlerts =
        CfnBudget.SubscriberProperty.builder()
            .subscriptionType("SNS")
            .address(alertsTopic.getTopicArn())
            .build();

    CfnBudget.Builder.create(this, "MonthlyBudget")
        .budget(
            CfnBudget.BudgetDataProperty.builder()
                .budgetName(config.name("monthly"))
                .budgetType("COST")
                .timeUnit("MONTHLY")
                .budgetLimit(
                    CfnBudget.SpendProperty.builder()
                        .amount(config.monthlyBudgetUsd())
                        .unit("USD")
                        .build())
                // Credits excluded: the alert must fire on real usage even while credits pay.
                .costTypes(
                    CfnBudget.CostTypesProperty.builder()
                        .includeCredit(false)
                        .includeRefund(false)
                        .build())
                .build())
        .notificationsWithSubscribers(
            BUDGET_ALERT_PERCENTAGES.stream()
                .map(percent ->
                    CfnBudget.NotificationWithSubscribersProperty.builder()
                        .notification(
                            CfnBudget.NotificationProperty.builder()
                                .notificationType("ACTUAL")
                                .comparisonOperator("GREATER_THAN")
                                .thresholdType("PERCENTAGE")
                                .threshold(percent)
                                .build())
                        .subscribers(Stream.of(toAlerts).toList())
                        .build())
                .toList())
        .build();
  }

  public Topic alertsTopic() {
    return alertsTopic;
  }
}
