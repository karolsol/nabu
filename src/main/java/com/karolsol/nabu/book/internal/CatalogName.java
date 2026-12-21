package com.karolsol.nabu.book.internal;

import java.text.Normalizer;
import java.util.Locale;
import lombok.NoArgsConstructor;

@NoArgsConstructor
final class CatalogName {

  static String normalize(String name) {
    return Normalizer.normalize(name.trim(), Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
  }
}
