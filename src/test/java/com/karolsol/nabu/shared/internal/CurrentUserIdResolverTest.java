package com.karolsol.nabu.shared.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.karolsol.nabu.shared.CurrentUserId;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.NativeWebRequest;

class CurrentUserIdResolverTest {

  @SuppressWarnings("unused")
  static class Fixture {
    void annotatedUuid(@CurrentUserId UUID id) {}

    void plainUuid(UUID id) {}

    void annotatedString(@CurrentUserId String id) {}
  }

  private final CurrentUserIdResolver resolver = new CurrentUserIdResolver();

  private final NativeWebRequest webRequest = mock(NativeWebRequest.class);

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private MethodParameter parameter(String methodName, Class<?> type) throws NoSuchMethodException {
    Method method = Fixture.class.getDeclaredMethod(methodName, type);
    return new MethodParameter(method, 0);
  }

  private void authenticate(Authentication authentication) {
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
  }

  @Test
  void supportsUuidParameterAnnotatedWithCurrentUserId() throws Exception {
    assertThat(resolver.supportsParameter(parameter("annotatedUuid", UUID.class))).isTrue();
  }

  @Test
  void doesNotSupportUuidParameterWithoutAnnotation() throws Exception {
    assertThat(resolver.supportsParameter(parameter("plainUuid", UUID.class))).isFalse();
  }

  @Test
  void doesNotSupportAnnotatedParameterOfOtherType() throws Exception {
    assertThat(resolver.supportsParameter(parameter("annotatedString", String.class))).isFalse();
  }

  @Test
  void resolvesUuidFromAuthenticationName() throws Exception {
    UUID id = UUID.randomUUID();
    authenticate(UsernamePasswordAuthenticationToken.authenticated(id.toString(), null, List.of()));

    Object result =
        resolver.resolveArgument(parameter("annotatedUuid", UUID.class), null, webRequest, null);

    assertThat(result).isEqualTo(id);
  }

  @Test
  void throwsWhenThereIsNoAuthentication() throws Exception {
    MethodParameter parameter = parameter("annotatedUuid", UUID.class);

    assertThatThrownBy(() -> resolver.resolveArgument(parameter, null, webRequest, null))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class)
        .hasMessage("No authenticated user");
  }

  @Test
  void throwsWhenAuthenticationHasNoName() throws Exception {
    Authentication authentication = mock(Authentication.class);
    when(authentication.getName()).thenReturn(null);
    authenticate(authentication);
    MethodParameter parameter = parameter("annotatedUuid", UUID.class);

    assertThatThrownBy(() -> resolver.resolveArgument(parameter, null, webRequest, null))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
  }
}
