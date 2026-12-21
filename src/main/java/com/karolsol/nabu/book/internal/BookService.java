package com.karolsol.nabu.book.internal;

import com.karolsol.nabu.book.BookDto;
import com.karolsol.nabu.book.CreateBookCommand;
import com.karolsol.nabu.book.internal.exception.BookResourceNotFoundException;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookService {

  private final BookRepository bookRepository;
  private final BookMapper bookMapper;
  private final AuthorRepository authorRepository;
  private final GenreRepository genreRepository;
  private final TagRepository tagRepository;

  @Transactional(readOnly = true)
  public List<BookDto> findAll(UUID ownerId) {
    return bookRepository.findAllByOwnerIdOrderByTitleAsc(ownerId).stream()
        .map(bookMapper::toDto)
        .toList();
  }

  @Transactional(readOnly = true)
  public BookDto findById(UUID ownerId, UUID id) {
    return bookMapper.toDto(getOwnedBook(ownerId, id));
  }

  @Transactional
  public BookDto create(UUID ownerId, CreateBookCommand command) {
    Instant now = Instant.now();
    BookEntity book = new BookEntity();
    book.setOwnerId(ownerId);
    book.setTitle(command.title().trim());
    book.setIsbn(command.isbn());
    book.setAuthors(findAuthors(ownerId, command.authorIds()));
    book.setGenres(findGenres(ownerId, command.genreIds()));
    book.setTags(findTags(ownerId, command.tagIds()));
    book.setCreatedAt(now);
    book.setUpdatedAt(now);
    return bookMapper.toDto(bookRepository.saveAndFlush(book));
  }

  @Transactional
  public BookDto update(UUID ownerId, UUID id, CreateBookCommand command) {
    BookEntity book = getOwnedBook(ownerId, id);
    book.setTitle(command.title().trim());
    book.setIsbn(command.isbn());
    book.getAuthors().clear();
    book.getAuthors().addAll(findAuthors(ownerId, command.authorIds()));
    book.getGenres().clear();
    book.getGenres().addAll(findGenres(ownerId, command.genreIds()));
    book.getTags().clear();
    book.getTags().addAll(findTags(ownerId, command.tagIds()));
    book.setUpdatedAt(Instant.now());
    return bookMapper.toDto(bookRepository.saveAndFlush(book));
  }

  @Transactional
  public void delete(UUID ownerId, UUID id) {
    bookRepository.delete(getOwnedBook(ownerId, id));
  }

  private BookEntity getOwnedBook(UUID ownerId, UUID id) {
    return bookRepository
        .findByIdAndOwnerId(id, ownerId)
        .orElseThrow(() -> new BookResourceNotFoundException("book", id));
  }

  private Set<AuthorEntity> findAuthors(UUID ownerId, Set<UUID> ids) {
    if (ids.isEmpty()) {
      return new LinkedHashSet<>();
    }
    List<AuthorEntity> authors = authorRepository.findAllByIdInAndOwnerId(ids, ownerId);
    if (authors.size() != ids.size()) {
      throw new BookResourceNotFoundException("author");
    }
    return new LinkedHashSet<>(authors);
  }

  private Set<GenreEntity> findGenres(UUID ownerId, Set<UUID> ids) {
    if (ids.isEmpty()) {
      return new LinkedHashSet<>();
    }
    List<GenreEntity> genres = genreRepository.findAllByIdInAndOwnerId(ids, ownerId);
    if (genres.size() != ids.size()) {
      throw new BookResourceNotFoundException("genre");
    }
    return new LinkedHashSet<>(genres);
  }

  private Set<TagEntity> findTags(UUID ownerId, Set<UUID> ids) {
    if (ids.isEmpty()) {
      return new LinkedHashSet<>();
    }
    List<TagEntity> tags = tagRepository.findAllByIdInAndOwnerId(ids, ownerId);
    if (tags.size() != ids.size()) {
      throw new BookResourceNotFoundException("tag");
    }
    return new LinkedHashSet<>(tags);
  }
}
