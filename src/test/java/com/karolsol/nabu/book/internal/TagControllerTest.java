package com.karolsol.nabu.book.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import com.karolsol.nabu.book.TagDto;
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
class TagControllerTest {

  private static final UUID OWNER_ID = UUID.randomUUID();
  private static final UUID OTHER_USER_ID = UUID.randomUUID();

  @Mock private TagService tagService;

  @InjectMocks private TagController tagController;

  private MockMvc mockMvc;

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(tagController)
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
    void returnsTagsOfCurrentUser() throws Exception {
      TagDto tag = new TagDto(UUID.randomUUID(), "Praca");
      when(tagService.findAll(OWNER_ID)).thenReturn(List.of(tag));

      mockMvc
          .perform(get("/api/v1/tags"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.length()").value(1))
          .andExpect(jsonPath("$[0].id").value(tag.id().toString()))
          .andExpect(jsonPath("$[0].name").value("Praca"));
      verify(tagService).findAll(OWNER_ID);
    }

    @Test
    void returnsEmptyListWhenUserHasNoTags() throws Exception {
      when(tagService.findAll(OWNER_ID)).thenReturn(List.of());

      mockMvc
          .perform(get("/api/v1/tags"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.length()").value(0));
      verify(tagService).findAll(OWNER_ID);
    }

    @Test
    void usesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      authenticateAs(OTHER_USER_ID);
      when(tagService.findAll(OTHER_USER_ID)).thenReturn(List.of());

      mockMvc.perform(get("/api/v1/tags")).andExpect(status().isOk());

      verify(tagService).findAll(OTHER_USER_ID);
      verify(tagService, org.mockito.Mockito.never()).findAll(OWNER_ID);
    }
  }

  @Nested
  class Create {

    @Test
    void returns201WithLocationAndBody() throws Exception {
      TagDto created = new TagDto(UUID.randomUUID(), "Praca");
      when(tagService.create(eq(OWNER_ID), any(CatalogNameCommand.class))).thenReturn(created);

      mockMvc
          .perform(
              post("/api/v1/tags")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand("Praca"))))
          .andExpect(status().isCreated())
          .andExpect(
              result ->
                  assertThat(result.getResponse().getHeader("Location"))
                      .endsWith("/api/v1/tags/" + created.id()))
          .andExpect(jsonPath("$.id").value(created.id().toString()))
          .andExpect(jsonPath("$.name").value("Praca"));
      verify(tagService).create(eq(OWNER_ID), any(CatalogNameCommand.class));
    }

    @Test
    void rejectsBlankNameWithBadRequest() throws Exception {
      mockMvc
          .perform(
              post("/api/v1/tags")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand(""))))
          .andExpect(status().isBadRequest());
      verifyNoInteractions(tagService);
    }
  }

  @Nested
  class FindById {

    @Test
    void returnsTagOfCurrentUser() throws Exception {
      TagDto tag = new TagDto(UUID.randomUUID(), "Praca");
      when(tagService.findById(OWNER_ID, tag.id())).thenReturn(tag);

      mockMvc
          .perform(get("/api/v1/tags/{id}", tag.id()))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.id").value(tag.id().toString()))
          .andExpect(jsonPath("$.name").value("Praca"));
      verify(tagService).findById(OWNER_ID, tag.id());
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID tagId = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);
      when(tagService.findById(OTHER_USER_ID, tagId)).thenReturn(new TagDto(tagId, "Praca"));

      mockMvc.perform(get("/api/v1/tags/{id}", tagId)).andExpect(status().isOk());

      verify(tagService).findById(OTHER_USER_ID, tagId);
      verify(tagService, org.mockito.Mockito.never()).findById(eq(OWNER_ID), any());
    }
  }

  @Nested
  class Update {

    @Test
    void returnsUpdatedTag() throws Exception {
      TagDto updated = new TagDto(UUID.randomUUID(), "Dom");
      when(tagService.update(eq(OWNER_ID), eq(updated.id()), any(CatalogNameCommand.class)))
          .thenReturn(updated);

      mockMvc
          .perform(
              put("/api/v1/tags/{id}", updated.id())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand("Dom"))))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.id").value(updated.id().toString()))
          .andExpect(jsonPath("$.name").value("Dom"));
      verify(tagService).update(eq(OWNER_ID), eq(updated.id()), any(CatalogNameCommand.class));
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID tagId = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);
      when(tagService.update(eq(OTHER_USER_ID), eq(tagId), any(CatalogNameCommand.class)))
          .thenReturn(new TagDto(tagId, "Dom"));

      mockMvc
          .perform(
              put("/api/v1/tags/{id}", tagId)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(jsonMapper.writeValueAsString(new CatalogNameCommand("Dom"))))
          .andExpect(status().isOk());

      verify(tagService).update(eq(OTHER_USER_ID), eq(tagId), any(CatalogNameCommand.class));
      verify(tagService, org.mockito.Mockito.never())
          .update(eq(OWNER_ID), any(), any(CatalogNameCommand.class));
    }
  }

  @Nested
  class Delete {

    @Test
    void returns204AndDeletesTag() throws Exception {
      UUID id = UUID.randomUUID();

      mockMvc.perform(delete("/api/v1/tags/{id}", id)).andExpect(status().isNoContent());
      verify(tagService).delete(OWNER_ID, id);
    }

    @Test
    void passesIdOfAuthenticatedUserNotAnyOther() throws Exception {
      UUID id = UUID.randomUUID();
      authenticateAs(OTHER_USER_ID);

      mockMvc.perform(delete("/api/v1/tags/{id}", id)).andExpect(status().isNoContent());

      verify(tagService).delete(OTHER_USER_ID, id);
      verify(tagService, org.mockito.Mockito.never()).delete(eq(OWNER_ID), any());
    }
  }
}
