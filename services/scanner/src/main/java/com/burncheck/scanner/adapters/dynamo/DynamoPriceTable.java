package com.burncheck.scanner.adapters.dynamo;

import com.burncheck.common.money.UnitPrice;
import com.burncheck.scanner.application.port.PriceTableStore;
import com.burncheck.scanner.domain.pricing.PriceTable;
import com.burncheck.store.items.PriceItem;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;

/**
 * The price table on {@code reference}: PutItem from the pricing job, one Query per region from the
 * scanner (never a table Scan). Items in another {@link PriceItem#FORMAT} are ignored.
 */
public final class DynamoPriceTable implements PriceTableStore {

  private final DynamoDbTable<PriceItem> reference;

  public DynamoPriceTable(DynamoDbEnhancedClient client, String tableName) {
    this.reference = client.table(tableName, TableSchema.fromBean(PriceItem.class));
  }

  @Override
  public void write(
      String region, String service, Map<String, UnitPrice> prices, Instant fetchedAt) {
    Map<String, Long> nano = new HashMap<>();
    prices.forEach((key, price) -> nano.put(key, price.nanoUsd()));
    PriceItem item = new PriceItem();
    item.setPk(PriceItem.pk(region));
    item.setSk(service);
    item.setPrices(nano);
    item.setFetchedAt(fetchedAt.toString());
    item.setFormat(PriceItem.FORMAT);
    reference.putItem(item);
  }

  @Override
  public PriceTable read(Collection<String> regions) {
    PriceTable.Builder table = PriceTable.builder();
    for (String region : regions) {
      reference
          .query(
              QueryConditional.keyEqualTo(
                  Key.builder().partitionValue(PriceItem.pk(region)).build()))
          .items()
          .forEach(item -> {
            if (Integer.valueOf(PriceItem.FORMAT).equals(item.getFormat())
                && item.getPrices() != null) {
              Map<String, UnitPrice> prices = new HashMap<>();
              item.getPrices().forEach((key, nano) -> prices.put(key, new UnitPrice(nano)));
              table.put(region, item.getSk(), prices);
            }
          });
    }
    return table.build();
  }
}
