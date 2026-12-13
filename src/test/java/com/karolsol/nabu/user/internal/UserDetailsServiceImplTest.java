package com.karolsol.nabu.user.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class UserDetailsServiceImplTest {
  private static final String EMAIL = "ada@example.com";

  @Mock private UserRepository userRepository;

  @InjectMocks private UserDetailsServiceImpl service;

  private UserEntity user(UUID id, boolean enabled) {
    return UserEntity.builder()
        .id(id)
        .email(EMAIL)
        .passwordHash("hashed-password")
        .isEnabled(enabled)
        .build();
  }

  @Test
  void returnsUserDetailsMappedFromEntity() {
    UUID id = UUID.randomUUID();
    when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user(id, true)));

    UserDetails result = service.loadUserByUsername(EMAIL);

    assertThat(result.getUsername()).isEqualTo(id.toString());
    assertThat(result.getPassword()).isEqualTo("hashed-password");
    assertThat(result.isEnabled()).isTrue();
    assertThat(result.getAuthorities()).isEmpty();
  }

  @Test
  void marksUserAsDisabledWhenEntityIsNotEnabled() {
    when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user(UUID.randomUUID(), false)));

    UserDetails result = service.loadUserByUsername(EMAIL);

    assertThat(result.isEnabled()).isFalse();
  }

  @Test
  void normalizesEmailBeforeLookup() {
    when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user(UUID.randomUUID(), true)));

    UserDetails result = service.loadUserByUsername("  Ada@Example.COM  ");

    assertThat(result).isNotNull();
  }

  @Test
  void throwsWhenUserDoesNotExist() {
    when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.loadUserByUsername("missing@example.com"))
        .isInstanceOf(UsernameNotFoundException.class)
        .hasMessage("email not found: missing@example.com");
  }

  @Test
  void usesOriginalEmailInNotFoundMessage() {
    when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.loadUserByUsername("  Missing@Example.com "))
        .isInstanceOf(UsernameNotFoundException.class)
        .hasMessage("email not found:   Missing@Example.com ");
  }
}
