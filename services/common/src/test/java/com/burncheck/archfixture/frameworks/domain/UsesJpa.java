package com.burncheck.archfixture.frameworks.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Breaks the rule: a JPA entity in the domain layer. */
@Entity
public class UsesJpa {
  @Id private String id;

  public String getId() {
    return id;
  }
}
