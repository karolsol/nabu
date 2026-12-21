package com.karolsol.nabu.book.internal;

import com.karolsol.nabu.book.AuthorDto;
import com.karolsol.nabu.book.GenreDto;
import com.karolsol.nabu.book.TagDto;
import org.mapstruct.Mapper;

@Mapper
public interface CatalogMapper {

  AuthorDto toDto(AuthorEntity entity);

  GenreDto toDto(GenreEntity entity);

  TagDto toDto(TagEntity entity);
}
