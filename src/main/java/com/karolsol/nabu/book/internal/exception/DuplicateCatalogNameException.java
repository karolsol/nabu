package com.karolsol.nabu.book.internal.exception;

import com.karolsol.nabu.shared.DomainException;
import org.springframework.http.HttpStatus;

public class DuplicateCatalogNameException extends DomainException {

  public DuplicateCatalogNameException(String resource, String name) {
    super(
        resource + ".duplicate",
        HttpStatus.CONFLICT,
        resource + " already exists with name: " + name);
  }
}
