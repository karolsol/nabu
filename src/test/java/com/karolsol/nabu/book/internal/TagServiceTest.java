package com.karolsol.nabu.book.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.karolsol.nabu.book.CatalogNameCommand;
import com.karolsol.nabu.book.TagDto;
import com.karolsol.nabu.book.internal.exception.BookResourceNotFoundException;
import com.karolsol.nabu.book.internal.exception.DuplicateCatalogNameException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class TagServiceTest {

  @Mock private TagRepository tagRepository;
  @Mock private CatalogMapper catalogMapper;

  @InjectMocks private TagService tagService;

  @Test
  void listsTagsForTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    TagEntity tag = tag(ownerId, "Fantasy");
    TagDto expected = new TagDto(UUID.randomUUID(), "Fantasy");
    when(tagRepository.findAllByOwnerIdOrderByNameAsc(ownerId)).thenReturn(List.of(tag));
    when(catalogMapper.toDto(tag)).thenReturn(expected);

    assertThat(tagService.findAll(ownerId)).containsExactly(expected);
  }

  @Test
  void findsATagOwnedByTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();
    TagEntity tag = tag(ownerId, "Fantasy");
    TagDto expected = new TagDto(tagId, "Fantasy");
    when(tagRepository.findByIdAndOwnerId(tagId, ownerId)).thenReturn(Optional.of(tag));
    when(catalogMapper.toDto(tag)).thenReturn(expected);

    assertThat(tagService.findById(ownerId, tagId)).isEqualTo(expected);
  }

  @Test
  void doesNotFindATagOwnedByAnotherUser() {
    UUID ownerId = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();
    when(tagRepository.findByIdAndOwnerId(tagId, ownerId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> tagService.findById(ownerId, tagId))
        .isInstanceOf(BookResourceNotFoundException.class)
        .hasMessage("tag not found: " + tagId);

    verifyNoInteractions(catalogMapper);
  }

  @Test
  void createsATagScopedToTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    TagDto expected = new TagDto(null, "Fantasy");
    when(tagRepository.findByOwnerIdAndNormalizedName(ownerId, "fantasy"))
        .thenReturn(Optional.empty());
    when(tagRepository.saveAndFlush(any(TagEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(catalogMapper.toDto(any(TagEntity.class))).thenReturn(expected);

    assertThat(tagService.create(ownerId, new CatalogNameCommand(" Fantasy "))).isEqualTo(expected);

    ArgumentCaptor<TagEntity> tagCaptor = ArgumentCaptor.forClass(TagEntity.class);
    verify(tagRepository).saveAndFlush(tagCaptor.capture());
    assertThat(tagCaptor.getValue().getName()).isEqualTo("Fantasy");
    assertThat(tagCaptor.getValue().getNormalizedName()).isEqualTo("fantasy");
    assertThat(tagCaptor.getValue().getOwnerId()).isEqualTo(ownerId);
  }

  @Test
  void rejectsDuplicateTagNamesForTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    TagEntity existing = tag(ownerId, "Fantasy");
    when(tagRepository.findByOwnerIdAndNormalizedName(ownerId, "fantasy"))
        .thenReturn(Optional.of(existing));

    assertThatThrownBy(() -> tagService.create(ownerId, new CatalogNameCommand("fantasy")))
        .isInstanceOf(DuplicateCatalogNameException.class)
        .hasMessage("tag already exists with name: fantasy");

    verify(tagRepository, never()).saveAndFlush(any(TagEntity.class));
  }

  @Test
  void updatesATagWithoutTreatingItsExistingNameAsADuplicate() {
    UUID ownerId = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();
    TagEntity existing = tag(ownerId, "Fantasy");
    existing.setId(tagId);
    TagDto expected = new TagDto(tagId, "Fantasy");
    when(tagRepository.findByIdAndOwnerId(tagId, ownerId)).thenReturn(Optional.of(existing));
    when(tagRepository.findByOwnerIdAndNormalizedName(ownerId, "fantasy"))
        .thenReturn(Optional.of(existing));
    when(tagRepository.saveAndFlush(existing)).thenReturn(existing);
    when(catalogMapper.toDto(existing)).thenReturn(expected);

    assertThat(tagService.update(ownerId, tagId, new CatalogNameCommand(" Fantasy ")))
        .isEqualTo(expected);

    verify(tagRepository).saveAndFlush(existing);
  }

  @Test
  void rejectsUpdatingATagToAnotherTagsName() {
    UUID ownerId = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();
    TagEntity tagToUpdate = tag(ownerId, "Mystery");
    tagToUpdate.setId(tagId);
    TagEntity existing = tag(ownerId, "Fantasy");
    existing.setId(UUID.randomUUID());
    when(tagRepository.findByIdAndOwnerId(tagId, ownerId)).thenReturn(Optional.of(tagToUpdate));
    when(tagRepository.findByOwnerIdAndNormalizedName(ownerId, "fantasy"))
        .thenReturn(Optional.of(existing));

    assertThatThrownBy(() -> tagService.update(ownerId, tagId, new CatalogNameCommand("Fantasy")))
        .isInstanceOf(DuplicateCatalogNameException.class)
        .hasMessage("tag already exists with name: Fantasy");

    verify(tagRepository, never()).saveAndFlush(any(TagEntity.class));
  }

  @Test
  void deletesATagOwnedByTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();
    TagEntity tag = tag(ownerId, "Fantasy");
    when(tagRepository.findByIdAndOwnerId(tagId, ownerId)).thenReturn(Optional.of(tag));

    tagService.delete(ownerId, tagId);

    verify(tagRepository).delete(tag);
  }

  @Test
  void translatesDatabaseDuplicateErrorsWhenSaving() {
    UUID ownerId = UUID.randomUUID();
    when(tagRepository.findByOwnerIdAndNormalizedName(ownerId, "fantasy"))
        .thenReturn(Optional.empty());
    when(tagRepository.saveAndFlush(any(TagEntity.class)))
        .thenThrow(new DataIntegrityViolationException("duplicate"));

    assertThatThrownBy(() -> tagService.create(ownerId, new CatalogNameCommand("Fantasy")))
        .isInstanceOf(DuplicateCatalogNameException.class)
        .hasMessage("tag already exists with name: Fantasy");
  }

  private static TagEntity tag(UUID ownerId, String name) {
    TagEntity tag = new TagEntity();
    tag.setOwnerId(ownerId);
    tag.setName(name);
    return tag;
  }
}
