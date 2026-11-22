/**
 * The DynamoDB tables of BurnCheck and, from prompt 9 on, the Enhanced Client repositories that
 * implement the services' application ports (docs/adr/0004-dynamodb-instead-of-dsql.md).
 *
 * <p>Only a service's adapters and entry packages may use this module, and this module uses no
 * service (LayerRules). Domain types stay free of AWS SDK types: item beans are mapped to domain
 * records here, never exposed.
 */
package com.burncheck.store;
