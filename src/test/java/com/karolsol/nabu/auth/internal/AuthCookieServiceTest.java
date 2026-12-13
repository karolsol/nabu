package com.karolsol.nabu.auth.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;

@ExtendWith(MockitoExtension.class)
class AuthCookieServiceTest {

  private static final Duration ACCESS_TTL = Duration.ofMinutes(15);
  private static final Duration REFRESH_TTL = Duration.ofDays(7);

  @Mock private JwtProperties jwtProperties;

  @InjectMocks private AuthCookieService service;

  @Nested
  class CreateAccessTokenCookie {

    @Test
    void buildsAccessCookie() {
      when(jwtProperties.accessTtl()).thenReturn(ACCESS_TTL);
      when(jwtProperties.secureCookie()).thenReturn(true);

      ResponseCookie cookie = service.createAccessTokenCookie("access-jwt");

      assertThat(cookie.getName()).isEqualTo("access_token");
      assertThat(cookie.getValue()).isEqualTo("access-jwt");
      assertThat(cookie.getPath()).isEqualTo("/");
      assertThat(cookie.getMaxAge()).isEqualTo(ACCESS_TTL);
      assertThat(cookie.isHttpOnly()).isTrue();
      assertThat(cookie.isSecure()).isTrue();
      assertThat(cookie.getSameSite()).isEqualTo("Strict");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void secureFlagFollowsConfiguration(boolean secure) {
      when(jwtProperties.accessTtl()).thenReturn(ACCESS_TTL);
      when(jwtProperties.secureCookie()).thenReturn(secure);

      ResponseCookie cookie = service.createAccessTokenCookie("access-jwt");

      assertThat(cookie.isSecure()).isEqualTo(secure);
    }
  }

  @Nested
  class CreateRefreshTokenCookie {

    @Test
    void buildsRefreshCookieRestrictedToRefreshPath() {
      when(jwtProperties.refreshTtl()).thenReturn(REFRESH_TTL);
      when(jwtProperties.secureCookie()).thenReturn(true);

      ResponseCookie cookie = service.createRefreshTokenCookie("refresh-jwt");

      assertThat(cookie.getName()).isEqualTo("refresh_token");
      assertThat(cookie.getValue()).isEqualTo("refresh-jwt");
      assertThat(cookie.getPath()).isEqualTo("/api/v1/auth/refresh");
      assertThat(cookie.getMaxAge()).isEqualTo(REFRESH_TTL);
      assertThat(cookie.isHttpOnly()).isTrue();
      assertThat(cookie.isSecure()).isTrue();
      assertThat(cookie.getSameSite()).isEqualTo("Strict");
    }
  }

  @Nested
  class DeleteCookie {

    @Test
    void buildsExpiredEmptyCookieForGivenNameAndPath() {
      when(jwtProperties.secureCookie()).thenReturn(true);

      ResponseCookie cookie = service.deleteCookie("refresh_token", "/api/v1/auth/refresh");

      assertThat(cookie.getName()).isEqualTo("refresh_token");
      assertThat(cookie.getValue()).isEmpty();
      assertThat(cookie.getPath()).isEqualTo("/api/v1/auth/refresh");
      assertThat(cookie.getMaxAge()).isEqualTo(Duration.ZERO);
      assertThat(cookie.isHttpOnly()).isTrue();
      assertThat(cookie.isSecure()).isTrue();
      assertThat(cookie.getSameSite()).isEqualTo("Strict");
    }
  }

  @Nested
  class ExtractCookie {

    @Test
    void returnsEmptyWhenRequestHasNoCookies() {
      MockHttpServletRequest request = new MockHttpServletRequest();

      assertThat(service.extractCookie(request, "access_token")).isEmpty();
    }

    @Test
    void returnsValueOfMatchingCookie() {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.setCookies(new Cookie("access_token", "access-jwt"));

      Optional<String> result = service.extractCookie(request, "access_token");

      assertThat(result).contains("access-jwt");
    }

    @Test
    void picksCookieByNameAmongOthers() {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.setCookies(
          new Cookie("other", "other-value"),
          new Cookie("access_token", "access-jwt"),
          new Cookie("refresh_token", "refresh-jwt"));

      assertThat(service.extractCookie(request, "access_token")).contains("access-jwt");
      assertThat(service.extractCookie(request, "refresh_token")).contains("refresh-jwt");
    }

    @Test
    void returnsEmptyWhenNoCookieMatchesName() {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.setCookies(new Cookie("other", "other-value"));

      assertThat(service.extractCookie(request, "access_token")).isEmpty();
    }
  }
}
