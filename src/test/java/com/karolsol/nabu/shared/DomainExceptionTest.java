package com.karolsol.nabu.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class DomainExceptionTest {

  private static class TestException extends DomainException {
    TestException(String code, HttpStatus category, String message) {
      super(code, category, message);
    }
  }

  @Test
  void exposesCodeCategoryAndMessage() {
    var exception = new TestException("USER_NOT_FOUND", HttpStatus.NOT_FOUND, "User not found");

    assertThat(exception.code()).isEqualTo("USER_NOT_FOUND");
    assertThat(exception.category()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(exception.getMessage()).isEqualTo("User not found");
  }
}
