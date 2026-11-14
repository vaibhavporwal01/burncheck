package com.burncheck.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.assertions.Match;
import software.amazon.awscdk.assertions.Template;

class OpsStackTest {

  private final Template template = TestApp.template(TestApp.stacks().ops());

  @Test
  void budgetIsFiftyDollarsAMonthWithCreditsExcluded() {
    template.hasResourceProperties(
        "AWS::Budgets::Budget",
        Map.of(
            "Budget",
            Match.objectLike(
                Map.of(
                    "BudgetType",
                    "COST",
                    "TimeUnit",
                    "MONTHLY",
                    "BudgetLimit",
                    Map.of("Amount", 50, "Unit", "USD"),
                    "CostTypes",
                    Match.objectLike(Map.of("IncludeCredit", false))))));
  }

  @Test
  void budgetAlertsAtFiftyEightyAndAHundredPercentOfActualSpend() {
    Map<String, Object> budget =
        template.findResources("AWS::Budgets::Budget").values().iterator().next();
    @SuppressWarnings("unchecked")
    List<Map<String, Map<String, Object>>> notifications =
        (List<Map<String, Map<String, Object>>>)
            ((Map<String, Object>) budget.get("Properties")).get("NotificationsWithSubscribers");

    assertEquals(
        List.of(50, 80, 100),
        notifications.stream()
            .map(n -> ((Number) n.get("Notification").get("Threshold")).intValue())
            .toList());
    notifications.forEach(n -> {
      assertEquals("ACTUAL", n.get("Notification").get("NotificationType"));
      assertEquals("PERCENTAGE", n.get("Notification").get("ThresholdType"));
    });
  }

  @Test
  void alertsTopicHasNoSubscriptionInCode() {
    template.resourceCountIs("AWS::SNS::Topic", 1);
    template.resourceCountIs("AWS::SNS::Subscription", 0);
  }

  @Test
  void onlyBudgetsAndCloudWatchFromThisAccountMayPublish() {
    // CDK merges the two service statements into one because they differ only by principal.
    template.hasResourceProperties(
        "AWS::SNS::TopicPolicy",
        Map.of(
            "PolicyDocument",
            Match.objectLike(
                Map.of(
                    "Statement",
                    Match.arrayWith(
                        List.of(
                            Match.objectLike(
                                Map.of(
                                    "Effect",
                                    "Allow",
                                    "Action",
                                    "sns:Publish",
                                    "Principal",
                                    Map.of(
                                        "Service",
                                        List.of(
                                            "budgets.amazonaws.com", "cloudwatch.amazonaws.com")),
                                    "Condition",
                                    Map.of(
                                        "StringEquals",
                                        Map.of("aws:SourceAccount", TestApp.ACCOUNT))))))))));
  }
}
