package com.burncheck.store.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.burncheck.store.Tables;
import com.burncheck.store.testing.DynamoDbLocal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

/** Runs on DynamoDB Local (Docker required; never skipped). */
class ItemsRoundTripTest {

  private static DynamoDbClient client;
  private static DynamoDbEnhancedClient enhanced;
  private static String prefix;

  @BeforeAll
  static void tables() {
    client = DynamoDbLocal.start();
    prefix = DynamoDbLocal.createAllTables(client);
    enhanced = DynamoDbEnhancedClient.builder().dynamoDbClient(client).build();
  }

  @Test
  void everyTableFromTablesAllExists() {
    List<String> names = client.listTables().tableNames();
    Tables.ALL.forEach(
        spec -> assertEquals(true, names.contains(spec.tableName(prefix)), spec.suffix()));
  }

  @Test
  void linkRoundTripsAndToStringHidesTheExternalId() {
    DynamoDbTable<LinkItem> links =
        enhanced.table(Tables.LINKS.tableName(prefix), TableSchema.fromBean(LinkItem.class));
    LinkItem link = new LinkItem();
    link.setUid("user-1");
    link.setLinkId("link-1");
    link.setAccountId("111122223333");
    link.setRoleArn("arn:aws:iam::111122223333:role/BurnCheckReadOnly-link-1");
    link.setExternalId("secret-external-id-0123456789abcdef");
    link.setStatus("CONNECTED");
    links.putItem(link);

    LinkItem read =
        links.getItem(Key.builder().partitionValue("user-1").sortValue("link-1").build());
    assertEquals("111122223333", read.getAccountId());
    assertEquals("secret-external-id-0123456789abcdef", read.getExternalId());
    assertEquals(1L, read.getVersion());
    assertFalse(read.toString().contains("secret"), read.toString());
    assertFalse(read.toString().contains("111122223333"), read.toString());
  }

  @Test
  void scanRoundTripsWithItsSummary() {
    DynamoDbTable<ScanItem> scans =
        enhanced.table(Tables.SCANS.tableName(prefix), TableSchema.fromBean(ScanItem.class));
    ScanItem scan = new ScanItem();
    scan.setUid("user-1");
    scan.setScanId("scan-1");
    scan.setLinkId("link-1");
    scan.setLinkSort("link-1#scan-1");
    scan.setStatus("PARTIAL");
    scan.setSeverityCounts(Map.of("HIGH", 2));
    scan.setCoverageGaps(List.of("eu-west-1|ec2|THROTTLED"));
    scan.setCoverageNotes(List.of("s3-acl-not-checked", "promo-credits-not-checked"));
    scan.setBurnLowCents(4088L);
    scan.setBurnHighCents(4538L);
    scan.setBurnBasis("RANGE_HIGH");
    scan.setRunwayOn("2026-12-30");
    scan.setRunwayDaysLeft(28L);
    scans.putItem(scan);

    ScanItem read =
        scans.getItem(Key.builder().partitionValue("user-1").sortValue("scan-1").build());
    assertEquals("PARTIAL", read.getStatus());
    assertEquals(Map.of("HIGH", 2), read.getSeverityCounts());
    assertEquals(List.of("eu-west-1|ec2|THROTTLED"), read.getCoverageGaps());
    assertEquals(
        List.of("s3-acl-not-checked", "promo-credits-not-checked"), read.getCoverageNotes());
    assertEquals(4088L, read.getBurnLowCents());
    assertEquals(4538L, read.getBurnHighCents());
    assertEquals("RANGE_HIGH", read.getBurnBasis());
    assertEquals("2026-12-30", read.getRunwayOn());
    assertEquals(28L, read.getRunwayDaysLeft());
  }

  @Test
  void pricesForOneRegionComeBackInOneQuery() {
    DynamoDbTable<PriceItem> reference =
        enhanced.table(Tables.REFERENCE.tableName(prefix), TableSchema.fromBean(PriceItem.class));
    reference.putItem(price("ap-south-1", "ec2", Map.of("t3.micro", 11_200_000L)));
    reference.putItem(price("ap-south-1", "vpc", Map.of("nat-hour", 56_000_000L)));
    reference.putItem(price("us-east-1", "ec2", Map.of("t3.micro", 10_400_000L)));

    List<PriceItem> read =
        reference
            .query(
                software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional.keyEqualTo(
                    Key.builder().partitionValue(PriceItem.pk("ap-south-1")).build()))
            .items()
            .stream()
            .toList();

    assertEquals(List.of("ec2", "vpc"), read.stream().map(PriceItem::getSk).toList());
    assertEquals(Map.of("t3.micro", 11_200_000L), read.get(0).getPrices());
    assertEquals(PriceItem.FORMAT, read.get(0).getFormat());
  }

  private static PriceItem price(String region, String service, Map<String, Long> prices) {
    PriceItem item = new PriceItem();
    item.setPk(PriceItem.pk(region));
    item.setSk(service);
    item.setPrices(prices);
    item.setFetchedAt("2026-12-01T02:00:00Z");
    item.setFormat(PriceItem.FORMAT);
    return item;
  }
}
