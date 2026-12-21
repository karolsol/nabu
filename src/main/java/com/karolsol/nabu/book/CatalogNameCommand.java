package com.karolsol.nabu.book;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CatalogNameCommand(@NotBlank @Size(max = 255) String name) {}
