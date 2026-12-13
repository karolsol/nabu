package com.karolsol.nabu.auth.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.karolsol.nabu.auth.LoginUserCommand;
import com.karolsol.nabu.auth.internal.AuthService.AuthTokens;
import com.karolsol.nabu.auth.internal.exception.InvalidJwtTokenException;
import com.karolsol.nabu.user.UserFacade;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  @Mock private AuthenticationManager authenticationManager;
  @Mock private JwtService jwtService;
  @Mock private UserFacade userFacade;

  @InjectMocks private AuthService authService;

  private final UUID userId = UUID.randomUUID();

  private UserDetails userDetails(String username) {
    return User.withUsername(username).password("hash").authorities(List.of()).build();
  }

  private Authentication authenticationFor(UserDetails principal) {
    return UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of());
  }

  private void stubTokens() {
    when(jwtService.generateAccessToken(userId)).thenReturn("access");
    when(jwtService.generateRefreshToken(userId)).thenReturn("refresh");
  }

  private Jwt jwtWithSubject(String subject) {
    return Jwt.withTokenValue("token").header("alg", "HS256").subject(subject).build();
  }

  private Jwt jwtWithoutSubject() {
    return Jwt.withTokenValue("token").header("alg", "HS256").claim("type", "REFRESH").build();
  }

  @Nested
  class Login {

    private final LoginUserCommand command = new LoginUserCommand("ada@example.com", "secret123");

    @Test
    void returnsTokensForAuthenticatedUser() {
      when(authenticationManager.authenticate(any()))
          .thenReturn(authenticationFor(userDetails(userId.toString())));
      stubTokens();

      AuthTokens result = authService.login(command);

      assertThat(result.accessToken()).isEqualTo("access");
      assertThat(result.refreshToken()).isEqualTo("refresh");
    }

    @Test
    void passesCredentialsToAuthenticationManager() {
      when(authenticationManager.authenticate(any()))
          .thenReturn(authenticationFor(userDetails(userId.toString())));
      stubTokens();

      authService.login(command);

      ArgumentCaptor<Authentication> captor = ArgumentCaptor.forClass(Authentication.class);
      verify(authenticationManager).authenticate(captor.capture());
      assertThat(captor.getValue().getPrincipal()).isEqualTo("ada@example.com");
      assertThat(captor.getValue().getCredentials()).isEqualTo("secret123");
      assertThat(captor.getValue().isAuthenticated()).isFalse();
    }

    @Test
    void throwsWhenPrincipalIsMissing() {
      Authentication authentication = mock(Authentication.class);
      when(authentication.getPrincipal()).thenReturn(null);
      when(authenticationManager.authenticate(any())).thenReturn(authentication);

      assertThatThrownBy(() -> authService.login(command))
          .isInstanceOf(InvalidJwtTokenException.class);
      verifyNoInteractions(jwtService);
    }

    @Test
    void throwsWhenUsernameIsNotUuid() {
      when(authenticationManager.authenticate(any()))
          .thenReturn(authenticationFor(userDetails("not-a-uuid")));

      assertThatThrownBy(() -> authService.login(command))
          .isInstanceOf(InvalidJwtTokenException.class);
      verifyNoInteractions(jwtService);
    }
  }

  @Nested
  class Refresh {

    @Test
    void returnsNewTokensForExistingUser() {
      when(jwtService.decodeToken("refresh-token")).thenReturn(jwtWithSubject(userId.toString()));
      when(userFacade.existsById(userId)).thenReturn(true);
      stubTokens();

      AuthTokens result = authService.refresh("refresh-token");

      assertThat(result.accessToken()).isEqualTo("access");
      assertThat(result.refreshToken()).isEqualTo("refresh");
    }

    @Test
    void throwsWhenSubjectIsMissing() {
      when(jwtService.decodeToken("refresh-token")).thenReturn(jwtWithoutSubject());

      assertThatThrownBy(() -> authService.refresh("refresh-token"))
          .isInstanceOf(InvalidJwtTokenException.class);
      verifyNoInteractions(userFacade);
    }

    @Test
    void throwsWhenUserNoLongerExists() {
      when(jwtService.decodeToken("refresh-token")).thenReturn(jwtWithSubject(userId.toString()));
      when(userFacade.existsById(userId)).thenReturn(false);

      assertThatThrownBy(() -> authService.refresh("refresh-token"))
          .isInstanceOf(InvalidJwtTokenException.class);
      verify(jwtService, never()).generateAccessToken(any());
      verify(jwtService, never()).generateRefreshToken(any());
    }

    @Test
    void throwsWhenSubjectIsNotUuid() {
      when(jwtService.decodeToken("refresh-token")).thenReturn(jwtWithSubject("not-a-uuid"));

      assertThatThrownBy(() -> authService.refresh("refresh-token"))
          .isInstanceOf(InvalidJwtTokenException.class);
      verifyNoInteractions(userFacade);
    }

    @Test
    void throwsWhenTokenCannotBeDecoded() {
      when(jwtService.decodeToken("bad-token")).thenThrow(new JwtException("invalid"));

      assertThatThrownBy(() -> authService.refresh("bad-token"))
          .isInstanceOf(InvalidJwtTokenException.class);
      verifyNoInteractions(userFacade);
    }
  }
}
