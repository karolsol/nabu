package com.karolsol.nabu.auth.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.karolsol.nabu.auth.LoginUserCommand;
import com.karolsol.nabu.auth.internal.AuthService.AuthTokens;
import com.karolsol.nabu.auth.internal.exception.InvalidJwtTokenException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

  @Mock private AuthService authService;
  @Mock private AuthCookieService cookieService;

  @InjectMocks private AuthController authController;

  private MockMvc mockMvc;

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  private final ResponseCookie accessCookie =
      ResponseCookie.from("access_token", "access-jwt")
          .path("/")
          .maxAge(Duration.ofMinutes(15))
          .build();

  private final ResponseCookie refreshCookie =
      ResponseCookie.from("refresh_token", "refresh-jwt")
          .path("/api/v1/auth/refresh")
          .maxAge(Duration.ofDays(7))
          .build();

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(authController).build();
  }

  private void stubTokenCookies() {
    when(cookieService.createAccessTokenCookie("access-jwt")).thenReturn(accessCookie);
    when(cookieService.createRefreshTokenCookie("refresh-jwt")).thenReturn(refreshCookie);
  }

  @Nested
  class Login {

    private final LoginUserCommand command = new LoginUserCommand("ada@example.com", "secret123");

    @Test
    void setsTokenCookiesAndReturnsMessage() throws Exception {
      when(authService.login(command)).thenReturn(new AuthTokens("access-jwt", "refresh-jwt"));
      stubTokenCookies();

      mockMvc
          .perform(
              post("/api/v1/auth/login")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(command)))
          .andExpect(status().isOk())
          .andExpect(
              result ->
                  assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).hasSize(2))
          .andExpect(cookie().value("access_token", "access-jwt"))
          .andExpect(cookie().path("access_token", "/"))
          .andExpect(cookie().maxAge("access_token", 900))
          .andExpect(cookie().value("refresh_token", "refresh-jwt"))
          .andExpect(cookie().path("refresh_token", "/api/v1/auth/refresh"))
          .andExpect(cookie().maxAge("refresh_token", 604800))
          .andExpect(jsonPath("$.message").value("Login successful"));
      verify(authService).login(command);
    }

    @Test
    void rejectsInvalidCommandWithBadRequest() throws Exception {
      var invalid = new LoginUserCommand("not-an-email", "short");

      mockMvc
          .perform(
              post("/api/v1/auth/login")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(invalid)))
          .andExpect(status().isBadRequest());
      verifyNoInteractions(authService);
    }
  }

  @Nested
  class Refresh {

    @Test
    void refreshesTokensUsingRefreshCookie() throws Exception {
      when(cookieService.extractCookie(any(HttpServletRequest.class), eq("refresh_token")))
          .thenReturn(Optional.of("old-refresh-jwt"));
      when(authService.refresh("old-refresh-jwt"))
          .thenReturn(new AuthTokens("access-jwt", "refresh-jwt"));
      stubTokenCookies();

      mockMvc
          .perform(
              post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", "old-refresh-jwt")))
          .andExpect(status().isOk())
          .andExpect(
              result ->
                  assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).hasSize(2))
          .andExpect(cookie().value("access_token", "access-jwt"))
          .andExpect(cookie().value("refresh_token", "refresh-jwt"))
          .andExpect(jsonPath("$.message").value("Token refreshed successfully"));
      verify(authService).refresh("old-refresh-jwt");
    }

    @Test
    void throwsWhenRefreshCookieIsMissing() {
      when(cookieService.extractCookie(any(HttpServletRequest.class), eq("refresh_token")))
          .thenReturn(Optional.empty());

      assertThatThrownBy(() -> mockMvc.perform(post("/api/v1/auth/refresh")))
          .hasCauseInstanceOf(InvalidJwtTokenException.class);
      verifyNoInteractions(authService);
    }
  }

  @Nested
  class Logout {

    @Test
    void clearsBothCookies() throws Exception {
      ResponseCookie deletedAccess =
          ResponseCookie.from("access_token", "").path("/").maxAge(0).build();
      ResponseCookie deletedRefresh =
          ResponseCookie.from("refresh_token", "").path("/api/v1/auth/refresh").maxAge(0).build();
      when(cookieService.deleteCookie("access_token", "/")).thenReturn(deletedAccess);
      when(cookieService.deleteCookie("refresh_token", "/api/v1/auth/refresh"))
          .thenReturn(deletedRefresh);

      mockMvc
          .perform(post("/api/v1/auth/logout"))
          .andExpect(status().isOk())
          .andExpect(
              result ->
                  assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).hasSize(2))
          .andExpect(cookie().value("access_token", ""))
          .andExpect(cookie().path("access_token", "/"))
          .andExpect(cookie().maxAge("access_token", 0))
          .andExpect(cookie().value("refresh_token", ""))
          .andExpect(cookie().path("refresh_token", "/api/v1/auth/refresh"))
          .andExpect(cookie().maxAge("refresh_token", 0))
          .andExpect(jsonPath("$.message").value("Logged out successfully"));
      verifyNoInteractions(authService);
    }
  }
}
