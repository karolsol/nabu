package com.karolsol.nabu.book;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;
import org.hibernate.validator.constraints.ISBN;

public record CreateBookCommand(
    @NotBlank @Size(min = 3, max = 255) String title,
    @ISBN @Size(max = 17) String isbn,
    @NotNull Set<UUID> authorIds,
    @NotNull Set<UUID> genreIds,
    @NotNull Set<UUID> tagIds) {}
