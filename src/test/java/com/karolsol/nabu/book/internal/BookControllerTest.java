package com.karolsol.nabu.book.internal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.karolsol.nabu.book.BookDto;
import com.karolsol.nabu.book.CreateBookCommand;
import com.karolsol.nabu.shared.internal.CurrentUserIdResolver;
import java.util.List;
import java.util.Set;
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
class BookControllerTest {

  private static final UUID OWNER_ID = UUID.randomUUID();
  private static final UUID OTHER_USER_ID = UUID.randomUUID();

  @Mock private BookService bookService;

  @InjectMocks private BookController bookController;

  private MockMvc mockMvc;

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(bookController)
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

  private static BookDto bookDto(UUID id, String title) {
    return new BookDto(id, title, null, Set.of(), Set.of(), Set.of(), null, null);
  }

  private static CreateBookCommand command(String title) {
    return new CreateBookCommand(title, null, Set.of(), Set.of(), Set.of());
  }

  @Nested
  class FindAll {

    @Test
    void returnsBooksOfCurrentUser() throws Exception {
      BookDto book = bookDto(UUID.randomUUID(), "Clean Code");
      when(bookService.findAll(OWNER_ID)).thenReturn(List.of(book));

      mockMvc
          .perform(get("/api/v1/books"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.length()").value(1))
          .andExpect(jsonPath("$[0].id").value(book.id().toString()))
          .andExpect(jsonPath("$[0].title").value("Clean Code"));
      verify(bookService).findAll(OWNER_ID);
    }

    @Test
    void returnsEmptyListWhenUserHasNoBooks() throws Exception {
      when(bookService.findAll(OWNER_ID)).thenReturn(List.of());

      mockMvc
          .perform(get("/api/v1/books"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.length()").value(0));
      verify(bookService).findAll(OWNER_ID);
    }

    @Test
    void usesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      authenticateAs(OTHER_USER_ID);
      when(bookService.findAll(OTHER_USER_ID)).thenReturn(List.of());

      mockMvc.perform(get("/api/v1/books")).andExpect(status().isOk());

      verify(bookService).findAll(OTHER_USER_ID);
      verify(bookService, never()).findAll(OWNER_ID);
    }
  }

  @Nested
  class Create {

    @Test
    void returns201WithLocationAndBody() throws Exception {
      BookDto created = bookDto(UUID.randomUUID(), "Clean Code");
      when(bookService.create(eq(OWNER_ID), any(CreateBookCommand.class))).thenReturn(created);

      mockMvc
          .perform(
              post("/api/v1/books")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(command("Clean Code"))))
          .andExpect(status().isCreated())
          .andExpect(
              result ->
                  org.assertj.core.api.Assertions.assertThat(
                          result.getResponse().getHeader("Location"))
                      .endsWith("/api/v1/books/" + created.id()))
          .andExpect(jsonPath("$.id").value(created.id().toString()))
          .andExpect(jsonPath("$.title").value("Clean Code"));
      verify(bookService).create(eq(OWNER_ID), any(CreateBookCommand.class));
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      authenticateAs(OTHER_USER_ID);
      BookDto created = bookDto(UUID.randomUUID(), "Clean Code");
      when(bookService.create(eq(OTHER_USER_ID), any(CreateBookCommand.class))).thenReturn(created);

      mockMvc
          .perform(
              post("/api/v1/books")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(command("Clean Code"))))
          .andExpect(status().isCreated());

      verify(bookService).create(eq(OTHER_USER_ID), any(CreateBookCommand.class));
      verify(bookService, never()).create(eq(OWNER_ID), any(CreateBookCommand.class));
    }
  }

  @Nested
  class FindById {

    @Test
    void returnsBookOfCurrentUser() throws Exception {
      BookDto book = bookDto(UUID.randomUUID(), "Clean Code");
      when(bookService.findById(OWNER_ID, book.id())).thenReturn(book);

      mockMvc
          .perform(get("/api/v1/books/{id}", book.id()))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.id").value(book.id().toString()))
          .andExpect(jsonPath("$.title").value("Clean Code"));
      verify(bookService).findById(OWNER_ID, book.id());
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID id = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);
      when(bookService.findById(OTHER_USER_ID, id)).thenReturn(bookDto(id, "Clean Code"));

      mockMvc.perform(get("/api/v1/books/{id}", id)).andExpect(status().isOk());

      verify(bookService).findById(OTHER_USER_ID, id);
      verify(bookService, never()).findById(eq(OWNER_ID), any());
    }
  }

  @Nested
  class Update {

    @Test
    void returnsUpdatedBook() throws Exception {
      BookDto updated = bookDto(UUID.randomUUID(), "Refactoring");
      when(bookService.update(eq(OWNER_ID), eq(updated.id()), any(CreateBookCommand.class)))
          .thenReturn(updated);

      mockMvc
          .perform(
              put("/api/v1/books/{id}", updated.id())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(command("Refactoring"))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.id").value(updated.id().toString()))
          .andExpect(jsonPath("$.title").value("Refactoring"));
      verify(bookService).update(eq(OWNER_ID), eq(updated.id()), any(CreateBookCommand.class));
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID id = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);
      when(bookService.update(eq(OTHER_USER_ID), eq(id), any(CreateBookCommand.class)))
          .thenReturn(bookDto(id, "Refactoring"));

      mockMvc
          .perform(
              put("/api/v1/books/{id}", id)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(command("Refactoring"))))
          .andExpect(status().isOk());

      verify(bookService).update(eq(OTHER_USER_ID), eq(id), any(CreateBookCommand.class));
      verify(bookService, never()).update(eq(OWNER_ID), any(), any(CreateBookCommand.class));
    }
  }

  @Nested
  class Delete {

    @Test
    void returns204AndDeletesBook() throws Exception {
      UUID id = UUID.randomUUID();

      mockMvc.perform(delete("/api/v1/books/{id}", id)).andExpect(status().isNoContent());
      verify(bookService).delete(OWNER_ID, id);
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID id = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);

      mockMvc.perform(delete("/api/v1/books/{id}", id)).andExpect(status().isNoContent());

      verify(bookService).delete(OTHER_USER_ID, id);
      verify(bookService, never()).delete(eq(OWNER_ID), any());
    }
  }
}
