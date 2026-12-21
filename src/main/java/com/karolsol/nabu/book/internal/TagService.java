package com.karolsol.nabu.book.internal;

import com.karolsol.nabu.book.CatalogNameCommand;
import com.karolsol.nabu.book.TagDto;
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
public class TagService {

  private final TagRepository tagRepository;
  private final CatalogMapper catalogMapper;

  @Transactional(readOnly = true)
  public List<TagDto> findAll(UUID ownerId) {
    return tagRepository.findAllByOwnerIdOrderByNameAsc(ownerId).stream()
        .map(catalogMapper::toDto)
        .toList();
  }

  @Transactional(readOnly = true)
  public TagDto findById(UUID ownerId, UUID id) {
    return catalogMapper.toDto(getOwnedTag(ownerId, id));
  }

  @Transactional
  public TagDto create(UUID ownerId, CatalogNameCommand command) {
    TagEntity tag = new TagEntity();
    tag.setName(command.name());
    tag.setOwnerId(ownerId);
    ensureNameAvailable(ownerId, tag.getNormalizedName(), tag.getName(), Optional.empty());
    return save(tag);
  }

  @Transactional
  public TagDto update(UUID ownerId, UUID id, CatalogNameCommand command) {
    TagEntity tag = getOwnedTag(ownerId, id);
    tag.setName(command.name());
    ensureNameAvailable(ownerId, tag.getNormalizedName(), tag.getName(), Optional.of(id));
    return save(tag);
  }

  @Transactional
  public void delete(UUID ownerId, UUID id) {
    tagRepository.delete(getOwnedTag(ownerId, id));
  }

  private TagEntity getOwnedTag(UUID ownerId, UUID id) {
    return tagRepository
        .findByIdAndOwnerId(id, ownerId)
        .orElseThrow(() -> new BookResourceNotFoundException("tag", id));
  }

  private void ensureNameAvailable(
      UUID ownerId, String normalizedName, String name, Optional<UUID> excludedId) {
    tagRepository
        .findByOwnerIdAndNormalizedName(ownerId, normalizedName)
        .filter(existing -> excludedId.map(id -> !id.equals(existing.getId())).orElse(true))
        .ifPresent(
            existing -> {
              throw new DuplicateCatalogNameException("tag", name);
            });
  }

  private TagDto save(TagEntity tag) {
    try {
      return catalogMapper.toDto(tagRepository.saveAndFlush(tag));
    } catch (DataIntegrityViolationException exception) {
      throw new DuplicateCatalogNameException("tag", tag.getName());
    }
  }
}
