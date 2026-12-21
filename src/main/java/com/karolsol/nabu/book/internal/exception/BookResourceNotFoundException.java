package com.karolsol.nabu.book.internal.exception;

import com.karolsol.nabu.shared.DomainException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public class BookResourceNotFoundException extends DomainException {

  public BookResourceNotFoundException(String resource, UUID id) {
    super(resource + ".not_found", HttpStatus.NOT_FOUND, resource + " not found: " + id);
  }

  public BookResourceNotFoundException(String resource) {
    super(resource + ".not_found", HttpStatus.NOT_FOUND, resource + " not found");
  }
}
