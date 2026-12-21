package com.karolsol.nabu.book.internal;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthorRepository extends JpaRepository<AuthorEntity, UUID> {
  List<AuthorEntity> findAllByOwnerIdOrderByNameAsc(UUID ownerId);

  Optional<AuthorEntity> findByIdAndOwnerId(UUID id, UUID ownerId);

  Optional<AuthorEntity> findByOwnerIdAndNormalizedName(UUID ownerId, String normalizedName);

  List<AuthorEntity> findAllByIdInAndOwnerId(Collection<UUID> ids, UUID ownerId);
}
