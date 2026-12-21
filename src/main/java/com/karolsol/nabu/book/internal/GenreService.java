package com.karolsol.nabu.book.internal;

import com.karolsol.nabu.book.CatalogNameCommand;
import com.karolsol.nabu.book.GenreDto;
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
public class GenreService {

  private final GenreRepository genreRepository;
  private final CatalogMapper catalogMapper;

  @Transactional(readOnly = true)
  public List<GenreDto> findAll(UUID ownerId) {
    return genreRepository.findAllByOwnerIdOrderByNameAsc(ownerId).stream()
        .map(catalogMapper::toDto)
        .toList();
  }

  @Transactional(readOnly = true)
  public GenreDto findById(UUID ownerId, UUID id) {
    return catalogMapper.toDto(getOwnedGenre(ownerId, id));
  }

  @Transactional
  public GenreDto create(UUID ownerId, CatalogNameCommand command) {
    GenreEntity genre = new GenreEntity();
    genre.setName(command.name());
    genre.setOwnerId(ownerId);
    ensureNameAvailable(ownerId, genre.getNormalizedName(), genre.getName(), Optional.empty());
    return save(genre);
  }

  @Transactional
  public GenreDto update(UUID ownerId, UUID id, CatalogNameCommand command) {
    GenreEntity genre = getOwnedGenre(ownerId, id);
    genre.setName(command.name());
    ensureNameAvailable(ownerId, genre.getNormalizedName(), genre.getName(), Optional.of(id));
    return save(genre);
  }

  @Transactional
  public void delete(UUID ownerId, UUID id) {
    genreRepository.delete(getOwnedGenre(ownerId, id));
  }

  private GenreEntity getOwnedGenre(UUID ownerId, UUID id) {
    return genreRepository
        .findByIdAndOwnerId(id, ownerId)
        .orElseThrow(() -> new BookResourceNotFoundException("genre", id));
  }

  private void ensureNameAvailable(
      UUID ownerId, String normalizedName, String name, Optional<UUID> excludedId) {
    genreRepository
        .findByOwnerIdAndNormalizedName(ownerId, normalizedName)
        .filter(existing -> excludedId.map(id -> !id.equals(existing.getId())).orElse(true))
        .ifPresent(
            existing -> {
              throw new DuplicateCatalogNameException("genre", name);
            });
  }

  private GenreDto save(GenreEntity genre) {
    try {
      return catalogMapper.toDto(genreRepository.saveAndFlush(genre));
    } catch (DataIntegrityViolationException exception) {
      throw new DuplicateCatalogNameException("genre", genre.getName());
    }
  }
}
