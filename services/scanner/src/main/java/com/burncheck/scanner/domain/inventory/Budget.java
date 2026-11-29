package com.burncheck.scanner.domain.inventory;

/** An AWS Budget (budgets:ViewBudget). Only its existence matters to the checks. */
public record Budget(String name) {}
