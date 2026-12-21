package com.karolsol.nabu.book.internal;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<TagEntity, UUID> {
  List<TagEntity> findAllByOwnerIdOrderByNameAsc(UUID ownerId);

  Optional<TagEntity> findByIdAndOwnerId(UUID id, UUID ownerId);

  Optional<TagEntity> findByOwnerIdAndNormalizedName(UUID ownerId, String normalizedName);

  List<TagEntity> findAllByIdInAndOwnerId(Collection<UUID> ids, UUID ownerId);
}
