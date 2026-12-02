package com.burncheck.scanner.domain.checks;

import com.burncheck.common.money.Runway;
import com.burncheck.scanner.domain.Finding;
import com.burncheck.scanner.domain.inventory.Inventory;
import java.util.List;

/** A check that needs the scan's runway, so it runs after every other check is priced. */
public interface RunwayCheck extends Check {

  List<Finding> evaluate(Inventory inventory, Runway runway);
}
