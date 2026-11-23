package com.doan.sflow.org.service;

import java.text.Normalizer;

/** Hàm H2 thay thế extension unaccent của PostgreSQL trong test (CREATE ALIAS trong org-test-schema.sql). */
public final class H2Functions {

  private H2Functions() {}

  public static String unaccent(String value) {
    if (value == null) return null;
    return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
  }
}