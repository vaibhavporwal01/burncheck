package com.burncheck.scanner.adapters.dynamo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.scanner.domain.InvalidLinkException;
import com.burncheck.scanner.domain.ScanTarget;
import com.burncheck.store.Tables;
import com.burncheck.store.items.LinkItem;
import com.burncheck.store.testing.DynamoDbLocal;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

/** DynamoDB Local (Docker required). */
class DynamoLinkReaderTest {

  private static final String SECRET = "test-external-id-0123456789abcdefABCDEF";
  private static final String ARN = "arn:aws:iam::111122223333:role/BurnCheckReadOnly-dev-test";

  private static DynamoDbTable<LinkItem> links;
  private static DynamoLinkReader reader;

  @BeforeAll
  static void tables() {
    var client = DynamoDbLocal.start();
    String prefix = DynamoDbLocal.createAllTables(client);
    DynamoDbEnhancedClient enhanced =
        DynamoDbEnhancedClient.builder().dynamoDbClient(client).build();
    String name = Tables.LINKS.tableName(prefix);
    links = enhanced.table(name, TableSchema.fromBean(LinkItem.class));
    reader = new DynamoLinkReader(enhanced, name);
  }

  @Test
  void readsAConnectedLink() {
    put("uid1", "l1", "CONNECTED", ARN, SECRET);
    ScanTarget target = reader.find("uid1", "l1").orElseThrow();
    assertEquals("111122223333", target.accountId());
    assertEquals(ARN, target.roleArn());
    assertEquals(SECRET, target.externalId().reveal());
  }

  @Test
  void anotherUsersLinkIsNotFound() {
    put("uid1", "l2", "CONNECTED", ARN, SECRET);
    assertTrue(reader.find("uid2", "l2").isEmpty());
    assertTrue(reader.find("uid1", "missing").isEmpty());
  }

  @Test
  void refusesLinksThatCannotBeScanned() {
    put("uid1", "pending", "PENDING", ARN, SECRET);
    put("uid1", "badArn", "CONNECTED", "arn:aws:iam::111122223333:role/Admin", SECRET);
    put("uid1", "noSecret", "CONNECTED", ARN, null);
    assertThrows(InvalidLinkException.class, () -> reader.find("uid1", "pending"));
    assertThrows(InvalidLinkException.class, () -> reader.find("uid1", "badArn"));
    assertThrows(InvalidLinkException.class, () -> reader.find("uid1", "noSecret"));
  }

  private static void put(String uid, String linkId, String status, String arn, String secret) {
    LinkItem item = new LinkItem();
    item.setUid(uid);
    item.setLinkId(linkId);
    item.setAccountId("111122223333");
    item.setRoleArn(arn);
    item.setExternalId(secret);
    item.setStatus(status);
    links.putItem(item);
  }
}
