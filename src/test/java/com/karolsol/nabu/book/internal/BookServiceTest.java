package com.karolsol.nabu.book.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.karolsol.nabu.book.BookDto;
import com.karolsol.nabu.book.CreateBookCommand;
import com.karolsol.nabu.book.internal.exception.BookResourceNotFoundException;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

  @Mock private BookRepository bookRepository;
  @Mock private BookMapper bookMapper;
  @Mock private AuthorRepository authorRepository;
  @Mock private GenreRepository genreRepository;
  @Mock private TagRepository tagRepository;

  @InjectMocks private BookService bookService;

  @Test
  void onlyListsBooksBelongingToTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    when(bookRepository.findAllByOwnerIdOrderByTitleAsc(ownerId)).thenReturn(List.of());

    assertThat(bookService.findAll(ownerId)).isEmpty();

    verify(bookRepository).findAllByOwnerIdOrderByTitleAsc(ownerId);
    verifyNoInteractions(bookMapper);
  }

  @Test
  void mapsEveryBookOwnedByTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    BookEntity book = mock(BookEntity.class);
    BookDto dto = mock(BookDto.class);
    when(bookRepository.findAllByOwnerIdOrderByTitleAsc(ownerId)).thenReturn(List.of(book));
    when(bookMapper.toDto(book)).thenReturn(dto);

    assertThat(bookService.findAll(ownerId)).containsExactly(dto);
  }

  @Test
  void findByIdReturnsMappedOwnedBook() {
    UUID ownerId = UUID.randomUUID();
    UUID bookId = UUID.randomUUID();
    BookEntity book = mock(BookEntity.class);
    BookDto dto = mock(BookDto.class);
    when(bookRepository.findByIdAndOwnerId(bookId, ownerId)).thenReturn(Optional.of(book));
    when(bookMapper.toDto(book)).thenReturn(dto);

    assertThat(bookService.findById(ownerId, bookId)).isSameAs(dto);
  }

  @Test
  void createStoresBookOwnedByCurrentUserWithTrimmedTitleAndAssociations() {
    UUID ownerId = UUID.randomUUID();
    UUID authorId = UUID.randomUUID();
    UUID genreId = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();
    AuthorEntity author = mock(AuthorEntity.class);
    GenreEntity genre = mock(GenreEntity.class);
    TagEntity tag = mock(TagEntity.class);
    BookDto dto = mock(BookDto.class);
    CreateBookCommand command =
        new CreateBookCommand(
            "  Clean Code  ", "9780132350884", Set.of(authorId), Set.of(genreId), Set.of(tagId));
    when(authorRepository.findAllByIdInAndOwnerId(Set.of(authorId), ownerId))
        .thenReturn(List.of(author));
    when(genreRepository.findAllByIdInAndOwnerId(Set.of(genreId), ownerId))
        .thenReturn(List.of(genre));
    when(tagRepository.findAllByIdInAndOwnerId(Set.of(tagId), ownerId)).thenReturn(List.of(tag));
    when(bookRepository.saveAndFlush(any(BookEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(bookMapper.toDto(any(BookEntity.class))).thenReturn(dto);

    BookDto result = bookService.create(ownerId, command);

    ArgumentCaptor<BookEntity> captor = ArgumentCaptor.forClass(BookEntity.class);
    verify(bookRepository).saveAndFlush(captor.capture());
    BookEntity saved = captor.getValue();
    assertThat(result).isSameAs(dto);
    assertThat(saved.getOwnerId()).isEqualTo(ownerId);
    assertThat(saved.getTitle()).isEqualTo("Clean Code");
    assertThat(saved.getIsbn()).isEqualTo("9780132350884");
    assertThat(saved.getAuthors()).containsExactly(author);
    assertThat(saved.getGenres()).containsExactly(genre);
    assertThat(saved.getTags()).containsExactly(tag);
    assertThat(saved.getCreatedAt()).isNotNull();
    assertThat(saved.getUpdatedAt()).isEqualTo(saved.getCreatedAt());
  }

  @Test
  void createWithoutAssociationsDoesNotQueryRepositories() {
    UUID ownerId = UUID.randomUUID();
    CreateBookCommand command = new CreateBookCommand("Title", null, Set.of(), Set.of(), Set.of());
    when(bookRepository.saveAndFlush(any(BookEntity.class)))
        .thenAnswer(
            invocation -> {
              // JPA-managed collections must stay mutable, so the entity must receive
              // a modifiable set even when no associations were supplied.
              BookEntity entity = invocation.getArgument(0);
              entity.getAuthors().add(mock(AuthorEntity.class));
              entity.getGenres().add(mock(GenreEntity.class));
              entity.getTags().add(mock(TagEntity.class));
              return entity;
            });
    when(bookMapper.toDto(any(BookEntity.class))).thenReturn(mock(BookDto.class));

    bookService.create(ownerId, command);

    ArgumentCaptor<BookEntity> captor = ArgumentCaptor.forClass(BookEntity.class);
    verify(bookRepository).saveAndFlush(captor.capture());
    assertThat(captor.getValue().getAuthors()).hasSize(1);
    assertThat(captor.getValue().getGenres()).hasSize(1);
    assertThat(captor.getValue().getTags()).hasSize(1);
    verifyNoInteractions(authorRepository, genreRepository, tagRepository);
  }

  @Test
  void rejectsAssociationIdsNotOwnedByTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    UUID authorId = UUID.randomUUID();
    CreateBookCommand command =
        new CreateBookCommand("A book title", null, Set.of(authorId), Set.of(), Set.of());
    when(authorRepository.findAllByIdInAndOwnerId(Set.of(authorId), ownerId)).thenReturn(List.of());

    assertThatThrownBy(() -> bookService.create(ownerId, command))
        .isInstanceOf(BookResourceNotFoundException.class)
        .hasMessage("author not found");

    verifyNoInteractions(genreRepository, tagRepository, bookRepository);
  }

  @Test
  void rejectsGenreIdsNotOwnedByTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    UUID genreId = UUID.randomUUID();
    CreateBookCommand command =
        new CreateBookCommand("A book title", null, Set.of(), Set.of(genreId), Set.of());
    when(genreRepository.findAllByIdInAndOwnerId(Set.of(genreId), ownerId)).thenReturn(List.of());

    assertThatThrownBy(() -> bookService.create(ownerId, command))
        .isInstanceOf(BookResourceNotFoundException.class)
        .hasMessage("genre not found");

    verifyNoInteractions(tagRepository, bookRepository);
  }

  @Test
  void rejectsTagIdsNotOwnedByTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();
    CreateBookCommand command =
        new CreateBookCommand("A book title", null, Set.of(), Set.of(), Set.of(tagId));
    when(tagRepository.findAllByIdInAndOwnerId(Set.of(tagId), ownerId)).thenReturn(List.of());

    assertThatThrownBy(() -> bookService.create(ownerId, command))
        .isInstanceOf(BookResourceNotFoundException.class)
        .hasMessage("tag not found");

    verifyNoInteractions(bookRepository);
  }

  @Test
  void updateReplacesFieldsAndAssociationsAndBumpsUpdatedAt() {
    UUID ownerId = UUID.randomUUID();
    UUID bookId = UUID.randomUUID();
    UUID newAuthorId = UUID.randomUUID();
    Instant createdAt = Instant.parse("2020-01-01T00:00:00Z");
    AuthorEntity oldAuthor = mock(AuthorEntity.class);
    AuthorEntity newAuthor = mock(AuthorEntity.class);
    GenreEntity oldGenre = mock(GenreEntity.class);
    TagEntity oldTag = mock(TagEntity.class);
    BookDto dto = mock(BookDto.class);

    BookEntity existing = new BookEntity();
    existing.setOwnerId(ownerId);
    existing.setTitle("Old title");
    existing.setIsbn("000");
    existing.setAuthors(new LinkedHashSet<>(Set.of(oldAuthor)));
    existing.setGenres(new LinkedHashSet<>(Set.of(oldGenre)));
    existing.setTags(new LinkedHashSet<>(Set.of(oldTag)));
    existing.setCreatedAt(createdAt);
    existing.setUpdatedAt(createdAt);

    CreateBookCommand command =
        new CreateBookCommand(" New title ", "123", Set.of(newAuthorId), Set.of(), Set.of());
    when(bookRepository.findByIdAndOwnerId(bookId, ownerId)).thenReturn(Optional.of(existing));
    when(authorRepository.findAllByIdInAndOwnerId(Set.of(newAuthorId), ownerId))
        .thenReturn(List.of(newAuthor));
    when(bookRepository.saveAndFlush(any(BookEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(bookMapper.toDto(any(BookEntity.class))).thenReturn(dto);

    BookDto result = bookService.update(ownerId, bookId, command);

    assertThat(result).isSameAs(dto);
    assertThat(existing.getTitle()).isEqualTo("New title");
    assertThat(existing.getIsbn()).isEqualTo("123");
    assertThat(existing.getAuthors()).containsExactly(newAuthor);
    assertThat(existing.getGenres()).isEmpty();
    assertThat(existing.getTags()).isEmpty();
    assertThat(existing.getCreatedAt()).isEqualTo(createdAt);
    assertThat(existing.getUpdatedAt()).isAfter(createdAt);
  }

  @Test
  void deleteRemovesOwnedBook() {
    UUID ownerId = UUID.randomUUID();
    UUID bookId = UUID.randomUUID();
    BookEntity book = new BookEntity();
    when(bookRepository.findByIdAndOwnerId(bookId, ownerId)).thenReturn(Optional.of(book));

    bookService.delete(ownerId, bookId);

    verify(bookRepository).delete(book);
  }

  @Test
  void doesNotReturnBooksOwnedByAnotherUser() {
    UUID ownerId = UUID.randomUUID();
    UUID bookId = UUID.randomUUID();
    when(bookRepository.findByIdAndOwnerId(bookId, ownerId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> bookService.findById(ownerId, bookId))
        .isInstanceOf(BookResourceNotFoundException.class)
        .hasMessage("book not found: " + bookId);

    verify(bookRepository).findByIdAndOwnerId(bookId, ownerId);
  }
}
