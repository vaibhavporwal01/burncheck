package com.burncheck.scanner.domain.checks;

import com.burncheck.common.checks.CheckDefinition;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import java.util.List;

/**
 * One check from the registry. Pure: reads the inventory, returns findings, never calls AWS. Its
 * name, severity, permissions and fix text live in {@link CheckDefinition} (services/common).
 */
public interface Check {

  CheckDefinition definition();

  List<Finding> evaluate(Inventory inventory);
}
