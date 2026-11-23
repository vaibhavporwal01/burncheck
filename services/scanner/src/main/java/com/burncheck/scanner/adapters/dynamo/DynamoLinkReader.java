package com.burncheck.scanner.adapters.dynamo;

import com.burncheck.scanner.application.port.LinkReader;
import com.burncheck.scanner.domain.ExternalId;
import com.burncheck.scanner.domain.InvalidLinkException;
import com.burncheck.scanner.domain.ScanTarget;
import com.burncheck.store.items.LinkItem;
import java.util.Optional;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

/**
 * Reads a link with one GetItem on {@code links} (the scanner's only access to that table). The key
 * includes the uid, so a scan can only ever reach its own user's link.
 */
public final class DynamoLinkReader implements LinkReader {

  static final String CONNECTED = "CONNECTED";

  private final DynamoDbTable<LinkItem> links;

  public DynamoLinkReader(DynamoDbEnhancedClient client, String tableName) {
    this.links = client.table(tableName, TableSchema.fromBean(LinkItem.class));
  }

  @Override
  public Optional<ScanTarget> find(String uid, String linkId) {
    LinkItem item =
        links.getItem(r ->
            r.key(Key.builder().partitionValue(uid).sortValue(linkId).build())
                .consistentRead(true));
    if (item == null) {
      return Optional.empty();
    }
    if (!CONNECTED.equals(item.getStatus())) {
      throw new InvalidLinkException("link is not connected");
    }
    if (item.getExternalId() == null) {
      throw new InvalidLinkException("link has no ExternalId");
    }
    return Optional.of(
        new ScanTarget(
            uid,
            linkId,
            item.getAccountId(),
            item.getRoleArn(),
            ExternalId.of(item.getExternalId())));
  }
}
