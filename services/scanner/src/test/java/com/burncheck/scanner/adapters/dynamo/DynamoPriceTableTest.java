package com.burncheck.scanner.adapters.dynamo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.common.money.UnitPrice;
import com.burncheck.scanner.domain.pricing.PriceTable;
import com.burncheck.store.Tables;
import com.burncheck.store.items.PriceItem;
import com.burncheck.store.testing.DynamoDbLocal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

/** DynamoDB Local (Docker required). */
class DynamoPriceTableTest {

  private static final Instant AT = Instant.parse("2026-12-07T02:00:00Z");

  private static DynamoPriceTable prices;
  private static DynamoDbTable<PriceItem> raw;

  @BeforeAll
  static void tables() {
    var client = DynamoDbLocal.start();
    String prefix = DynamoDbLocal.createAllTables(client);
    DynamoDbEnhancedClient enhanced =
        DynamoDbEnhancedClient.builder().dynamoDbClient(client).build();
    String name = Tables.REFERENCE.tableName(prefix);
    prices = new DynamoPriceTable(enhanced, name);
    raw = enhanced.table(name, TableSchema.fromBean(PriceItem.class));
  }

  @Test
  void writesAndReadsBackOnlyTheAskedRegions() {
    prices.write("ap-south-1", "ec2", Map.of("t3.micro", UnitPrice.ofUsd("0.0112")), AT);
    prices.write("ap-south-1", "vpc", Map.of("nat-hour", UnitPrice.ofUsd("0.056")), AT);
    prices.write("us-east-1", "ec2", Map.of("t3.micro", UnitPrice.ofUsd("0.0104")), AT);

    PriceTable table = prices.read(List.of("ap-south-1", "eu-west-1"));

    assertEquals(
        Optional.of(UnitPrice.ofUsd("0.0112")), table.get("ap-south-1", "ec2", "t3.micro"));
    assertEquals(Optional.of(UnitPrice.ofUsd("0.056")), table.get("ap-south-1", "vpc", "nat-hour"));
    assertTrue(table.get("us-east-1", "ec2", "t3.micro").isEmpty(), "not asked for");
    assertTrue(table.get("eu-west-1", "ec2", "t3.micro").isEmpty(), "never written");
  }

  @Test
  void aWriteReplacesTheWholeServiceItem() {
    prices.write("sa-east-1", "ec2", Map.of("a", new UnitPrice(1), "b", new UnitPrice(2)), AT);
    prices.write("sa-east-1", "ec2", Map.of("a", new UnitPrice(3)), AT);

    PriceTable table = prices.read(List.of("sa-east-1"));

    assertEquals(Optional.of(new UnitPrice(3)), table.get("sa-east-1", "ec2", "a"));
    assertTrue(table.get("sa-east-1", "ec2", "b").isEmpty());
  }

  @Test
  void itemsInAnotherFormatAreIgnored() {
    PriceItem old = new PriceItem();
    old.setPk(PriceItem.pk("ca-central-1"));
    old.setSk("ec2");
    old.setPrices(Map.of("t3.micro", 1L));
    old.setFetchedAt(AT.toString());
    old.setFormat(PriceItem.FORMAT + 1);
    raw.putItem(old);

    assertTrue(prices.read(List.of("ca-central-1")).isEmpty());
  }
}
