package com.karolsol.nabu.book.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.karolsol.nabu.book.CatalogNameCommand;
import com.karolsol.nabu.book.GenreDto;
import com.karolsol.nabu.book.internal.exception.BookResourceNotFoundException;
import com.karolsol.nabu.book.internal.exception.DuplicateCatalogNameException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class GenreServiceTest {

  @Mock private GenreRepository genreRepository;
  @Mock private CatalogMapper catalogMapper;

  @InjectMocks private GenreService genreService;

  @Test
  void findAllMapsEveryGenreOwnedByTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    GenreEntity genre = genreOwnedBy(ownerId, UUID.randomUUID(), "Science Fiction");
    GenreDto dto = new GenreDto(null, "Science Fiction");
    when(genreRepository.findAllByOwnerIdOrderByNameAsc(ownerId)).thenReturn(List.of(genre));
    when(catalogMapper.toDto(genre)).thenReturn(dto);

    assertThat(genreService.findAll(ownerId)).containsExactly(dto);
  }

  @Test
  void findByIdReturnsMappedOwnedGenre() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    GenreEntity genre = genreOwnedBy(ownerId, id, "Science Fiction");
    GenreDto dto = new GenreDto(id, "Science Fiction");
    when(genreRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.of(genre));
    when(catalogMapper.toDto(genre)).thenReturn(dto);

    assertThat(genreService.findById(ownerId, id)).isSameAs(dto);
  }

  @Test
  void findByIdRejectsGenreNotOwnedByTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    when(genreRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> genreService.findById(ownerId, id))
        .isInstanceOf(BookResourceNotFoundException.class)
        .hasMessage("genre not found: " + id);
  }

  @Test
  void createsGenreScopedToTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    when(genreRepository.findByOwnerIdAndNormalizedName(ownerId, "science fiction"))
        .thenReturn(Optional.empty());
    when(genreRepository.saveAndFlush(any(GenreEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(catalogMapper.toDto(any(GenreEntity.class)))
        .thenReturn(new GenreDto(null, "Science Fiction"));

    GenreDto result = genreService.create(ownerId, new CatalogNameCommand(" Science Fiction "));

    assertThat(result.name()).isEqualTo("Science Fiction");
    ArgumentCaptor<GenreEntity> captor = ArgumentCaptor.forClass(GenreEntity.class);
    verify(genreRepository).saveAndFlush(captor.capture());
    assertThat(captor.getValue().getOwnerId()).isEqualTo(ownerId);
    assertThat(captor.getValue().getName()).isEqualTo("Science Fiction");
    assertThat(captor.getValue().getNormalizedName()).isEqualTo("science fiction");
  }

  @Test
  void rejectsDuplicateNamesForTheSameUser() {
    UUID ownerId = UUID.randomUUID();
    GenreEntity existing = genreOwnedBy(ownerId, UUID.randomUUID(), "Science Fiction");
    when(genreRepository.findByOwnerIdAndNormalizedName(ownerId, "science fiction"))
        .thenReturn(Optional.of(existing));

    assertThatThrownBy(
            () -> genreService.create(ownerId, new CatalogNameCommand("science fiction")))
        .isInstanceOf(DuplicateCatalogNameException.class)
        .hasMessage("genre already exists with name: science fiction");

    verify(genreRepository, never()).saveAndFlush(any(GenreEntity.class));
  }

  @Test
  void translatesDataIntegrityViolationIntoDuplicateName() {
    UUID ownerId = UUID.randomUUID();
    when(genreRepository.findByOwnerIdAndNormalizedName(ownerId, "science fiction"))
        .thenReturn(Optional.empty());
    when(genreRepository.saveAndFlush(any(GenreEntity.class)))
        .thenThrow(new DataIntegrityViolationException("unique constraint"));

    assertThatThrownBy(
            () -> genreService.create(ownerId, new CatalogNameCommand("science fiction")))
        .isInstanceOf(DuplicateCatalogNameException.class)
        .hasMessage("genre already exists with name: science fiction");
  }

  @Test
  void updateRenamesOwnedGenre() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    GenreEntity existing = genreOwnedBy(ownerId, id, "Old Name");
    GenreDto dto = new GenreDto(id, "Fantasy");
    when(genreRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.of(existing));
    when(genreRepository.findByOwnerIdAndNormalizedName(ownerId, "fantasy"))
        .thenReturn(Optional.empty());
    when(genreRepository.saveAndFlush(any(GenreEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(catalogMapper.toDto(any(GenreEntity.class))).thenReturn(dto);

    GenreDto result = genreService.update(ownerId, id, new CatalogNameCommand("Fantasy"));

    assertThat(result).isSameAs(dto);
    assertThat(existing.getName()).isEqualTo("Fantasy");
    verify(genreRepository).saveAndFlush(existing);
  }

  @Test
  void updateKeepsOwnNameWithoutReportingDuplicate() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    GenreEntity existing = genreOwnedBy(ownerId, id, "Science Fiction");
    GenreDto dto = new GenreDto(id, "Science Fiction");
    when(genreRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.of(existing));
    when(genreRepository.findByOwnerIdAndNormalizedName(ownerId, "science fiction"))
        .thenReturn(Optional.of(existing));
    when(genreRepository.saveAndFlush(any(GenreEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(catalogMapper.toDto(any(GenreEntity.class))).thenReturn(dto);

    assertThat(genreService.update(ownerId, id, new CatalogNameCommand("Science Fiction")))
        .isSameAs(dto);
    verify(genreRepository).saveAndFlush(existing);
  }

  @Test
  void updateRejectsNameOwnedByAnotherGenre() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    GenreEntity target = genreOwnedBy(ownerId, id, "Old Name");
    GenreEntity other = genreOwnedBy(ownerId, UUID.randomUUID(), "Fantasy");
    when(genreRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.of(target));
    when(genreRepository.findByOwnerIdAndNormalizedName(ownerId, "fantasy"))
        .thenReturn(Optional.of(other));

    assertThatThrownBy(() -> genreService.update(ownerId, id, new CatalogNameCommand("Fantasy")))
        .isInstanceOf(DuplicateCatalogNameException.class)
        .hasMessage("genre already exists with name: Fantasy");

    verify(genreRepository, never()).saveAndFlush(any(GenreEntity.class));
  }

  @Test
  void deleteRemovesOwnedGenre() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    GenreEntity genre = genreOwnedBy(ownerId, id, "Science Fiction");
    when(genreRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.of(genre));

    genreService.delete(ownerId, id);

    verify(genreRepository).delete(genre);
  }

  @Test
  void deleteRejectsGenreNotOwnedByTheCurrentUser() {
    UUID ownerId = UUID.randomUUID();
    UUID id = UUID.randomUUID();
    when(genreRepository.findByIdAndOwnerId(id, ownerId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> genreService.delete(ownerId, id))
        .isInstanceOf(BookResourceNotFoundException.class)
        .hasMessage("genre not found: " + id);

    verify(genreRepository, never()).delete(any(GenreEntity.class));
  }

  private static GenreEntity genreOwnedBy(UUID ownerId, UUID id, String name) {
    GenreEntity genre = new GenreEntity();
    genre.setId(id);
    genre.setOwnerId(ownerId);
    genre.setName(name);
    return genre;
  }
}
