package com.karolsol.nabu.book.internal;

import com.karolsol.nabu.book.AuthorDto;
import com.karolsol.nabu.book.CatalogNameCommand;
import com.karolsol.nabu.book.internal.exception.BookResourceNotFoundException;
import com.karolsol.nabu.book.internal.exception.DuplicateCatalogNameException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthorService {

  private final AuthorRepository authorRepository;
  private final CatalogMapper catalogMapper;

  @Transactional(readOnly = true)
  public List<AuthorDto> findAll(UUID ownerId) {
    return authorRepository.findAllByOwnerIdOrderByNameAsc(ownerId).stream()
        .map(catalogMapper::toDto)
        .toList();
  }

  @Transactional(readOnly = true)
  public AuthorDto findById(UUID ownerId, UUID id) {
    return catalogMapper.toDto(getOwnedAuthor(ownerId, id));
  }

  @Transactional
  public AuthorDto create(UUID ownerId, CatalogNameCommand command) {
    AuthorEntity author = new AuthorEntity();
    author.setName(command.name());
    author.setOwnerId(ownerId);
    ensureNameAvailable(ownerId, author.getNormalizedName(), author.getName(), Optional.empty());
    return save(author);
  }

  @Transactional
  public AuthorDto update(UUID ownerId, UUID id, CatalogNameCommand command) {
    AuthorEntity author = getOwnedAuthor(ownerId, id);
    author.setName(command.name());
    ensureNameAvailable(ownerId, author.getNormalizedName(), author.getName(), Optional.of(id));
    return save(author);
  }

  @Transactional
  public void delete(UUID ownerId, UUID id) {
    authorRepository.delete(getOwnedAuthor(ownerId, id));
  }

  private AuthorEntity getOwnedAuthor(UUID ownerId, UUID id) {
    return authorRepository
        .findByIdAndOwnerId(id, ownerId)
        .orElseThrow(() -> new BookResourceNotFoundException("author", id));
  }

  private void ensureNameAvailable(
      UUID ownerId, String normalizedName, String name, Optional<UUID> excludedId) {
    authorRepository
        .findByOwnerIdAndNormalizedName(ownerId, normalizedName)
        .filter(existing -> excludedId.map(id -> !id.equals(existing.getId())).orElse(true))
        .ifPresent(
            existing -> {
              throw new DuplicateCatalogNameException("author", name);
            });
  }

  private AuthorDto save(AuthorEntity author) {
    try {
      return catalogMapper.toDto(authorRepository.saveAndFlush(author));
    } catch (DataIntegrityViolationException exception) {
      throw new DuplicateCatalogNameException("author", author.getName());
    }
  }
}
