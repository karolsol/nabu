package com.karolsol.nabu.book.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
    name = "genres",
    uniqueConstraints = @UniqueConstraint(columnNames = {"owner_id", "normalized_name"}))
public class GenreEntity {
  @Id
  @GeneratedValue
  @UuidGenerator(style = UuidGenerator.Style.TIME)
  private UUID id;

  @Column(nullable = false, length = 255)
  private String name;

  @Column(name = "normalized_name", nullable = false, length = 255)
  private String normalizedName;

  @Column(name = "owner_id", nullable = false)
  private UUID ownerId;

  public void setName(String name) {
    this.name = name.trim();
    this.normalizedName = CatalogName.normalize(this.name);
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof GenreEntity genre
        && ownerId != null
        && ownerId.equals(genre.ownerId)
        && normalizedName != null
        && normalizedName.equals(genre.normalizedName);
  }

  @Override
  public int hashCode() {
    return ownerId == null || normalizedName == null
        ? System.identityHashCode(this)
        : 31 * ownerId.hashCode() + normalizedName.hashCode();
  }
}
