package com.karolsol.nabu.book.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.karolsol.nabu.book.AuthorDto;
import com.karolsol.nabu.book.CatalogNameCommand;
import com.karolsol.nabu.shared.internal.CurrentUserIdResolver;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class AuthorControllerTest {

  private static final UUID OWNER_ID = UUID.randomUUID();
  private static final UUID OTHER_USER_ID = UUID.randomUUID();

  @Mock private AuthorService authorService;

  @InjectMocks private AuthorController authorController;

  private MockMvc mockMvc;

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(authorController)
            .setCustomArgumentResolvers(new CurrentUserIdResolver())
            .build();
    authenticateAs(OWNER_ID);
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private static void authenticateAs(UUID userId) {
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of());
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
  }

  @Nested
  class FindAll {

    @Test
    void returnsAuthorsOfCurrentUser() throws Exception {
      AuthorDto author = new AuthorDto(UUID.randomUUID(), "Ada Lovelace");
      when(authorService.findAll(OWNER_ID)).thenReturn(List.of(author));

      mockMvc
          .perform(get("/api/v1/authors"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.length()").value(1))
          .andExpect(jsonPath("$[0].id").value(author.id().toString()))
          .andExpect(jsonPath("$[0].name").value("Ada Lovelace"));
      verify(authorService).findAll(OWNER_ID);
    }

    @Test
    void returnsEmptyListWhenUserHasNoAuthors() throws Exception {
      when(authorService.findAll(OWNER_ID)).thenReturn(List.of());

      mockMvc
          .perform(get("/api/v1/authors"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.length()").value(0));
      verify(authorService).findAll(OWNER_ID);
    }

    @Test
    void usesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      authenticateAs(OTHER_USER_ID);
      when(authorService.findAll(OTHER_USER_ID)).thenReturn(List.of());

      mockMvc.perform(get("/api/v1/authors")).andExpect(status().isOk());

      verify(authorService).findAll(OTHER_USER_ID);
      verify(authorService, never()).findAll(OWNER_ID);
    }
  }

  @Nested
  class Create {

    @Test
    void returns201WithLocationAndBody() throws Exception {
      AuthorDto created = new AuthorDto(UUID.randomUUID(), "Ada Lovelace");
      when(authorService.create(eq(OWNER_ID), any(CatalogNameCommand.class))).thenReturn(created);

      mockMvc
          .perform(
              post("/api/v1/authors")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand("Ada Lovelace"))))
          .andExpect(status().isCreated())
          .andExpect(
              result ->
                  assertThat(result.getResponse().getHeader("Location"))
                      .endsWith("/api/v1/authors/" + created.id()))
          .andExpect(jsonPath("$.id").value(created.id().toString()))
          .andExpect(jsonPath("$.name").value("Ada Lovelace"));
      verify(authorService).create(eq(OWNER_ID), any(CatalogNameCommand.class));
    }

    @Test
    void rejectsBlankNameWithBadRequest() throws Exception {
      mockMvc
          .perform(
              post("/api/v1/authors")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand(""))))
          .andExpect(status().isBadRequest());
      verifyNoInteractions(authorService);
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      authenticateAs(OTHER_USER_ID);
      AuthorDto created = new AuthorDto(UUID.randomUUID(), "Ada Lovelace");
      when(authorService.create(eq(OTHER_USER_ID), any(CatalogNameCommand.class)))
          .thenReturn(created);

      mockMvc
          .perform(
              post("/api/v1/authors")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand("Ada Lovelace"))))
          .andExpect(status().isCreated());

      verify(authorService).create(eq(OTHER_USER_ID), any(CatalogNameCommand.class));
      verify(authorService, never()).create(eq(OWNER_ID), any(CatalogNameCommand.class));
    }
  }

  @Nested
  class FindById {

    @Test
    void returnsAuthorOfCurrentUser() throws Exception {
      AuthorDto author = new AuthorDto(UUID.randomUUID(), "Ada Lovelace");
      when(authorService.findById(OWNER_ID, author.id())).thenReturn(author);

      mockMvc
          .perform(get("/api/v1/authors/{id}", author.id()))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.id").value(author.id().toString()))
          .andExpect(jsonPath("$.name").value("Ada Lovelace"));
      verify(authorService).findById(OWNER_ID, author.id());
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID id = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);
      when(authorService.findById(OTHER_USER_ID, id)).thenReturn(new AuthorDto(id, "Ada Lovelace"));

      mockMvc.perform(get("/api/v1/authors/{id}", id)).andExpect(status().isOk());

      verify(authorService).findById(OTHER_USER_ID, id);
      verify(authorService, never()).findById(eq(OWNER_ID), any());
    }
  }

  @Nested
  class Update {

    @Test
    void returnsUpdatedAuthor() throws Exception {
      AuthorDto updated = new AuthorDto(UUID.randomUUID(), "Grace Hopper");
      when(authorService.update(eq(OWNER_ID), eq(updated.id()), any(CatalogNameCommand.class)))
          .thenReturn(updated);

      mockMvc
          .perform(
              put("/api/v1/authors/{id}", updated.id())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand("Grace Hopper"))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.id").value(updated.id().toString()))
          .andExpect(jsonPath("$.name").value("Grace Hopper"));
      verify(authorService).update(eq(OWNER_ID), eq(updated.id()), any(CatalogNameCommand.class));
    }

    @Test
    void rejectsBlankNameWithBadRequest() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/authors/{id}", UUID.randomUUID())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand(""))))
          .andExpect(status().isBadRequest());
      verifyNoInteractions(authorService);
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID id = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);
      when(authorService.update(eq(OTHER_USER_ID), eq(id), any(CatalogNameCommand.class)))
          .thenReturn(new AuthorDto(id, "Grace Hopper"));

      mockMvc
          .perform(
              put("/api/v1/authors/{id}", id)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand("Grace Hopper"))))
          .andExpect(status().isOk());

      verify(authorService).update(eq(OTHER_USER_ID), eq(id), any(CatalogNameCommand.class));
      verify(authorService, never()).update(eq(OWNER_ID), any(), any(CatalogNameCommand.class));
    }
  }

  @Nested
  class Delete {

    @Test
    void returns204AndDeletesAuthor() throws Exception {
      UUID id = UUID.randomUUID();

      mockMvc.perform(delete("/api/v1/authors/{id}", id)).andExpect(status().isNoContent());
      verify(authorService).delete(OWNER_ID, id);
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID id = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);

      mockMvc.perform(delete("/api/v1/authors/{id}", id)).andExpect(status().isNoContent());

      verify(authorService).delete(OTHER_USER_ID, id);
      verify(authorService, never()).delete(eq(OWNER_ID), any());
    }
  }
}
