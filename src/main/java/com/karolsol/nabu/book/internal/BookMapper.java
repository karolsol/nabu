package com.karolsol.nabu.book.internal;

import com.karolsol.nabu.book.BookDto;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;

@Mapper(uses = CatalogMapper.class, injectionStrategy = InjectionStrategy.CONSTRUCTOR)
public interface BookMapper {

  BookDto toDto(BookEntity entity);
}
