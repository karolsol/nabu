package com.karolsol.nabu.book;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record BookDto(
    UUID id,
    String title,
    String isbn,
    Set<AuthorDto> authors,
    Set<GenreDto> genres,
    Set<TagDto> tags,
    Instant createdAt,
    Instant updatedAt) {}
