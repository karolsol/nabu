package com.karolsol.nabu.auth.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

@ExtendWith(MockitoExtension.class)
class JwtServiceTest {

  private static final Duration ACCESS_TTL = Duration.ofMinutes(15);
  private static final Duration REFRESH_TTL = Duration.ofDays(7);

  @Mock private JwtEncoder encoder;
  @Mock private JwtDecoder refreshJwtDecoder;
  @Mock private JwtProperties props;

  private JwtService service;

  private final UUID userId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    service = new JwtService(encoder, refreshJwtDecoder, props);
  }

  private Jwt jwt(String value) {
    return Jwt.withTokenValue(value).header("alg", "HS256").claim("sub", "x").build();
  }

  private JwtEncoderParameters captureEncoderParameters() {
    ArgumentCaptor<JwtEncoderParameters> captor =
        ArgumentCaptor.forClass(JwtEncoderParameters.class);
    verify(encoder).encode(captor.capture());
    return captor.getValue();
  }

  @Test
  void generatesAccessTokenWithAccessClaims() {
    when(props.accessTtl()).thenReturn(ACCESS_TTL);
    when(encoder.encode(any(JwtEncoderParameters.class))).thenReturn(jwt("access-token"));

    String token = service.generateAccessToken(userId);

    assertThat(token).isEqualTo("access-token");

    JwtEncoderParameters params = captureEncoderParameters();
    JwtClaimsSet claims = params.getClaims();
    Instant issuedAt = claims.getClaimAsInstant("iat");
    Instant expiresAt = claims.getClaimAsInstant("exp");

    assertThat(params.getJwsHeader().getAlgorithm()).isEqualTo(MacAlgorithm.HS256);
    assertThat(claims.getClaimAsString("sub")).isEqualTo(userId.toString());
    assertThat(claims.getClaimAsString("type")).isEqualTo(JwtTokenType.ACCESS.toString());
    assertThat(Duration.between(issuedAt, expiresAt)).isEqualTo(ACCESS_TTL);
  }

  @Test
  void generatesRefreshTokenWithRefreshClaims() {
    when(props.refreshTtl()).thenReturn(REFRESH_TTL);
    when(encoder.encode(any(JwtEncoderParameters.class))).thenReturn(jwt("refresh-token"));

    String token = service.generateRefreshToken(userId);

    assertThat(token).isEqualTo("refresh-token");

    JwtClaimsSet claims = captureEncoderParameters().getClaims();
    Instant issuedAt = claims.getClaimAsInstant("iat");
    Instant expiresAt = claims.getClaimAsInstant("exp");

    assertThat(claims.getClaimAsString("sub")).isEqualTo(userId.toString());
    assertThat(claims.getClaimAsString("type")).isEqualTo(JwtTokenType.REFRESH.toString());
    assertThat(Duration.between(issuedAt, expiresAt)).isEqualTo(REFRESH_TTL);
  }

  @Test
  void decodesTokenUsingRefreshDecoder() {
    Jwt decoded = jwt("refresh-token");
    when(refreshJwtDecoder.decode("refresh-token")).thenReturn(decoded);

    Jwt result = service.decodeToken("refresh-token");

    assertThat(result).isSameAs(decoded);
  }
}
