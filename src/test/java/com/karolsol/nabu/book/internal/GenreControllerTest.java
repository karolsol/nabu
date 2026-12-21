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

import com.karolsol.nabu.book.CatalogNameCommand;
import com.karolsol.nabu.book.GenreDto;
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
class GenreControllerTest {

  private static final UUID OWNER_ID = UUID.randomUUID();
  private static final UUID OTHER_USER_ID = UUID.randomUUID();

  @Mock private GenreService genreService;

  @InjectMocks private GenreController genreController;

  private MockMvc mockMvc;

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(genreController)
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
    void returnsGenresOfCurrentUser() throws Exception {
      GenreDto genre = new GenreDto(UUID.randomUUID(), "Science Fiction");
      when(genreService.findAll(OWNER_ID)).thenReturn(List.of(genre));

      mockMvc
          .perform(get("/api/v1/genres"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.length()").value(1))
          .andExpect(jsonPath("$[0].id").value(genre.id().toString()))
          .andExpect(jsonPath("$[0].name").value("Science Fiction"));
      verify(genreService).findAll(OWNER_ID);
    }

    @Test
    void returnsEmptyListWhenUserHasNoGenres() throws Exception {
      when(genreService.findAll(OWNER_ID)).thenReturn(List.of());

      mockMvc
          .perform(get("/api/v1/genres"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.length()").value(0));
      verify(genreService).findAll(OWNER_ID);
    }

    @Test
    void usesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      authenticateAs(OTHER_USER_ID);
      when(genreService.findAll(OTHER_USER_ID)).thenReturn(List.of());

      mockMvc.perform(get("/api/v1/genres")).andExpect(status().isOk());

      verify(genreService).findAll(OTHER_USER_ID);
      verify(genreService, never()).findAll(OWNER_ID);
    }
  }

  @Nested
  class Create {

    @Test
    void returns201WithLocationAndBody() throws Exception {
      GenreDto created = new GenreDto(UUID.randomUUID(), "Science Fiction");
      when(genreService.create(eq(OWNER_ID), any(CatalogNameCommand.class))).thenReturn(created);

      mockMvc
          .perform(
              post("/api/v1/genres")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      jsonMapper.writeValueAsString(new CatalogNameCommand("Science Fiction"))))
          .andExpect(status().isCreated())
          .andExpect(
              result ->
                  assertThat(result.getResponse().getHeader("Location"))
                      .endsWith("/api/v1/genres/" + created.id()))
          .andExpect(jsonPath("$.id").value(created.id().toString()))
          .andExpect(jsonPath("$.name").value("Science Fiction"));
      verify(genreService).create(eq(OWNER_ID), any(CatalogNameCommand.class));
    }

    @Test
    void rejectsBlankNameWithBadRequest() throws Exception {
      mockMvc
          .perform(
              post("/api/v1/genres")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand(""))))
          .andExpect(status().isBadRequest());
      verifyNoInteractions(genreService);
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      authenticateAs(OTHER_USER_ID);
      GenreDto created = new GenreDto(UUID.randomUUID(), "Science Fiction");
      when(genreService.create(eq(OTHER_USER_ID), any(CatalogNameCommand.class)))
          .thenReturn(created);

      mockMvc
          .perform(
              post("/api/v1/genres")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      jsonMapper.writeValueAsString(new CatalogNameCommand("Science Fiction"))))
          .andExpect(status().isCreated());

      verify(genreService).create(eq(OTHER_USER_ID), any(CatalogNameCommand.class));
      verify(genreService, never()).create(eq(OWNER_ID), any(CatalogNameCommand.class));
    }
  }

  @Nested
  class FindById {

    @Test
    void returnsGenreOfCurrentUser() throws Exception {
      GenreDto genre = new GenreDto(UUID.randomUUID(), "Science Fiction");
      when(genreService.findById(OWNER_ID, genre.id())).thenReturn(genre);

      mockMvc
          .perform(get("/api/v1/genres/{id}", genre.id()))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.id").value(genre.id().toString()))
          .andExpect(jsonPath("$.name").value("Science Fiction"));
      verify(genreService).findById(OWNER_ID, genre.id());
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID id = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);
      when(genreService.findById(OTHER_USER_ID, id))
          .thenReturn(new GenreDto(id, "Science Fiction"));

      mockMvc.perform(get("/api/v1/genres/{id}", id)).andExpect(status().isOk());

      verify(genreService).findById(OTHER_USER_ID, id);
      verify(genreService, never()).findById(eq(OWNER_ID), any());
    }
  }

  @Nested
  class Update {

    @Test
    void returnsUpdatedGenre() throws Exception {
      GenreDto updated = new GenreDto(UUID.randomUUID(), "Fantasy");
      when(genreService.update(eq(OWNER_ID), eq(updated.id()), any(CatalogNameCommand.class)))
          .thenReturn(updated);

      mockMvc
          .perform(
              put("/api/v1/genres/{id}", updated.id())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand("Fantasy"))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.id").value(updated.id().toString()))
          .andExpect(jsonPath("$.name").value("Fantasy"));
      verify(genreService).update(eq(OWNER_ID), eq(updated.id()), any(CatalogNameCommand.class));
    }

    @Test
    void rejectsBlankNameWithBadRequest() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/genres/{id}", UUID.randomUUID())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand(""))))
          .andExpect(status().isBadRequest());
      verifyNoInteractions(genreService);
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID id = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);
      when(genreService.update(eq(OTHER_USER_ID), eq(id), any(CatalogNameCommand.class)))
          .thenReturn(new GenreDto(id, "Fantasy"));

      mockMvc
          .perform(
              put("/api/v1/genres/{id}", id)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand("Fantasy"))))
          .andExpect(status().isOk());

      verify(genreService).update(eq(OTHER_USER_ID), eq(id), any(CatalogNameCommand.class));
      verify(genreService, never()).update(eq(OWNER_ID), any(), any(CatalogNameCommand.class));
    }
  }

  @Nested
  class Delete {

    @Test
    void returns204AndDeletesGenre() throws Exception {
      UUID id = UUID.randomUUID();

      mockMvc.perform(delete("/api/v1/genres/{id}", id)).andExpect(status().isNoContent());
      verify(genreService).delete(OWNER_ID, id);
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID id = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);

      mockMvc.perform(delete("/api/v1/genres/{id}", id)).andExpect(status().isNoContent());

      verify(genreService).delete(OTHER_USER_ID, id);
      verify(genreService, never()).delete(eq(OWNER_ID), any());
    }
  }
}
