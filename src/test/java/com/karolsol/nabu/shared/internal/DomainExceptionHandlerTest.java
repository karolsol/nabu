package com.karolsol.nabu.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.karolsol.nabu.shared.DomainException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

class DomainExceptionHandlerTest {

  private static class TestException extends DomainException {
    TestException(String code, HttpStatus category, String message) {
      super(code, category, message);
    }
  }

  private final DomainExceptionHandler handler = new DomainExceptionHandler();

  @Test
  void mapsDomainExceptionToProblemDetail() {
    var exception = new TestException("EMAIL_TAKEN", HttpStatus.CONFLICT, "Email already in use");

    ProblemDetail result = handler.handle(exception);

    assertThat(result.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
    assertThat(result.getDetail()).isEqualTo("Email already in use");
    assertThat(result.getProperties()).containsEntry("code", "EMAIL_TAKEN");
  }
}
