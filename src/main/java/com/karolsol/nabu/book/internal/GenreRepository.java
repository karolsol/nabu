package com.karolsol.nabu.book.internal;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GenreRepository extends JpaRepository<GenreEntity, UUID> {
  List<GenreEntity> findAllByOwnerIdOrderByNameAsc(UUID ownerId);

  Optional<GenreEntity> findByIdAndOwnerId(UUID id, UUID ownerId);

  Optional<GenreEntity> findByOwnerIdAndNormalizedName(UUID ownerId, String normalizedName);

  List<GenreEntity> findAllByIdInAndOwnerId(Collection<UUID> ids, UUID ownerId);
}
