package com.karolsol.nabu.book.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookRepository extends JpaRepository<BookEntity, UUID> {
  List<BookEntity> findAllByOwnerIdOrderByTitleAsc(UUID ownerId);

  Optional<BookEntity> findByIdAndOwnerId(UUID id, UUID ownerId);

  boolean existsByIdAndOwnerId(UUID id, UUID ownerId);
}
