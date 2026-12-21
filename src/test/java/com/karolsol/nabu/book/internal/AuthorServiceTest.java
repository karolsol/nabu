package com.karolsol.nabu.book.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.karolsol.nabu.book.AuthorDto;
import com.karolsol.nabu.book.CatalogNameCommand;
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
class AuthorServiceTest {

  @Mock private AuthorRepository authorRepository;
  @Mock private CatalogMapper catalogMapper;

  @InjectMocks private AuthorService authorService;

  @Test
  void findAllMapsEveryAuthorOwnedByTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    AuthorEntity author = authorOwnedBy(ownerId, UUID.randomUUID(), "Ada Lovelace");
    AuthorDto dto = new AuthorDto(null, "Ada Lovelace");
    when(authorRepository.findAllByOwnerIdOrderByNameAsc(ownerId)).thenReturn(List.of(author));
    when(catalogMapper.toDto(author)).thenReturn(dto);

    assertThat(authorService.findAll(ownerId)).containsExactly(dto);
  }

  @Test
  void findByIdReturnsMappedOwnedAuthor() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    AuthorEntity author = authorOwnedBy(ownerId, id, "Ada Lovelace");
    AuthorDto dto = new AuthorDto(id, "Ada Lovelace");
    when(authorRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.of(author));
    when(catalogMapper.toDto(author)).thenReturn(dto);

    assertThat(authorService.findById(ownerId, id)).isSameAs(dto);
  }

  @Test
  void findByIdRejectsAuthorNotOwnedByTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    when(authorRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> authorService.findById(ownerId, id))
        .isInstanceOf(BookResourceNotFoundException.class)
        .hasMessage("author not found: " + id);
  }

  @Test
  void createsAnAuthorScopedToTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    when(authorRepository.findByOwnerIdAndNormalizedName(ownerId, "ada lovelace"))
        .thenReturn(Optional.empty());
    when(authorRepository.saveAndFlush(any(AuthorEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(catalogMapper.toDto(any(AuthorEntity.class)))
        .thenReturn(new AuthorDto(null, "Ada Lovelace"));

    AuthorDto result = authorService.create(ownerId, new CatalogNameCommand(" Ada Lovelace "));

    assertThat(result.name()).isEqualTo("Ada Lovelace");
    ArgumentCaptor<AuthorEntity> authorCaptor = ArgumentCaptor.forClass(AuthorEntity.class);
    verify(authorRepository).saveAndFlush(authorCaptor.capture());
    assertThat(authorCaptor.getValue().getOwnerId()).isEqualTo(ownerId);
    assertThat(authorCaptor.getValue().getName()).isEqualTo("Ada Lovelace");
    assertThat(authorCaptor.getValue().getNormalizedName()).isEqualTo("ada lovelace");
  }

  @Test
  void rejectsDuplicateNamesForTheSameUser() {
    UUID ownerId = UUID.randomUUID();
    AuthorEntity existing = authorOwnedBy(ownerId, UUID.randomUUID(), "Ada Lovelace");
    when(authorRepository.findByOwnerIdAndNormalizedName(ownerId, "ada lovelace"))
        .thenReturn(Optional.of(existing));

    assertThatThrownBy(() -> authorService.create(ownerId, new CatalogNameCommand("ada lovelace")))
        .isInstanceOf(DuplicateCatalogNameException.class)
        .hasMessage("author already exists with name: ada lovelace");

    verify(authorRepository, never()).saveAndFlush(any(AuthorEntity.class));
  }

  @Test
  void translatesDataIntegrityViolationIntoDuplicateName() {
    UUID ownerId = UUID.randomUUID();
    when(authorRepository.findByOwnerIdAndNormalizedName(ownerId, "ada lovelace"))
        .thenReturn(Optional.empty());
    when(authorRepository.saveAndFlush(any(AuthorEntity.class)))
        .thenThrow(new DataIntegrityViolationException("unique constraint"));

    assertThatThrownBy(() -> authorService.create(ownerId, new CatalogNameCommand("ada lovelace")))
        .isInstanceOf(DuplicateCatalogNameException.class)
        .hasMessage("author already exists with name: ada lovelace");
  }

  @Test
  void updateRenamesOwnedAuthor() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    AuthorEntity existing = authorOwnedBy(ownerId, id, "Old Name");
    AuthorDto dto = new AuthorDto(id, "New Name");
    when(authorRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.of(existing));
    when(authorRepository.findByOwnerIdAndNormalizedName(ownerId, "new name"))
        .thenReturn(Optional.empty());
    when(authorRepository.saveAndFlush(any(AuthorEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(catalogMapper.toDto(any(AuthorEntity.class))).thenReturn(dto);

    AuthorDto result = authorService.update(ownerId, id, new CatalogNameCommand("New Name"));

    assertThat(result).isSameAs(dto);
    assertThat(existing.getName()).isEqualTo("New Name");
    verify(authorRepository).saveAndFlush(existing);
  }

  @Test
  void updateKeepsOwnNameWithoutReportingDuplicate() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    AuthorEntity existing = authorOwnedBy(ownerId, id, "Ada Lovelace");
    AuthorDto dto = new AuthorDto(id, "Ada Lovelace");
    when(authorRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.of(existing));
    when(authorRepository.findByOwnerIdAndNormalizedName(ownerId, "ada lovelace"))
        .thenReturn(Optional.of(existing));
    when(authorRepository.saveAndFlush(any(AuthorEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(catalogMapper.toDto(any(AuthorEntity.class))).thenReturn(dto);

    assertThat(authorService.update(ownerId, id, new CatalogNameCommand("Ada Lovelace")))
        .isSameAs(dto);
    verify(authorRepository).saveAndFlush(existing);
  }

  @Test
  void updateRejectsNameOwnedByAnotherAuthor() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    AuthorEntity target = authorOwnedBy(ownerId, id, "Old Name");
    AuthorEntity other = authorOwnedBy(ownerId, UUID.randomUUID(), "Ada Lovelace");
    when(authorRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.of(target));
    when(authorRepository.findByOwnerIdAndNormalizedName(ownerId, "ada lovelace"))
        .thenReturn(Optional.of(other));

    assertThatThrownBy(
            () -> authorService.update(ownerId, id, new CatalogNameCommand("Ada Lovelace")))
        .isInstanceOf(DuplicateCatalogNameException.class)
        .hasMessage("author already exists with name: Ada Lovelace");

    verify(authorRepository, never()).saveAndFlush(any(AuthorEntity.class));
  }

  @Test
  void deleteRemovesOwnedAuthor() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    AuthorEntity author = authorOwnedBy(ownerId, id, "Ada Lovelace");
    when(authorRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.of(author));

    authorService.delete(ownerId, id);

    verify(authorRepository).delete(author);
  }

  private static AuthorEntity authorOwnedBy(UUID ownerId, UUID id, String name) {
    AuthorEntity author = new AuthorEntity();
    author.setId(id);
    author.setOwnerId(ownerId);
    author.setName(name);
    return author;
  }
}
