package com.karolsol.nabu.user;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

import com.karolsol.nabu.user.internal.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserFacadeTest {
  @Mock UserRepository userRepository;

  @InjectMocks UserFacade userFacade;

  private final UUID id = UUID.randomUUID();

  @Test
  void shouldReturnTrueWhenUserExists() {
    when(userRepository.existsById(id)).thenReturn(true);
    assertTrue(userFacade.existsById(id));
  }

  @Test
  void shouldReturnFalseWhenUserDoesNotExist() {
    when(userRepository.existsById(id)).thenReturn(false);
    assertFalse(userFacade.existsById(id));
  }
}
