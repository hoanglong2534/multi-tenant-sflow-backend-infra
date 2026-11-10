package com.doan.sflow.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Minimal OOXML writer for small API exports; cells are emitted as inline strings or numbers.
 * Formatting added for BE-34: auto-fitted column widths, a bold grey header row (style s=1)
 * and a frozen first row so headers stay visible while scrolling.
 */
public final class XlsxWorkbookWriter {
  private XlsxWorkbookWriter() {}

  public static byte[] write(Map<String, List<List<?>>> sheets) {
    if (sheets == null || sheets.isEmpty())
      throw new IllegalArgumentException("At least one sheet is required");
    try {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      try (ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
        entry(zip, "[Content_Types].xml", contentTypes(sheets.size()));
        entry(
            zip,
            "_rels/.rels",
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Relationships"
                + " xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship"
                + " Id=\"rId1\""
                + " Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\""
                + " Target=\"xl/workbook.xml\"/></Relationships>");
        entry(zip, "xl/workbook.xml", workbook(sheets));
        entry(zip, "xl/_rels/workbook.xml.rels", workbookRels(sheets.size()));
        entry(zip, "xl/styles.xml", styles());
        int index = 1;
        for (List<List<?>> rows : sheets.values())
          entry(zip, "xl/worksheets/sheet" + index++ + ".xml", worksheet(rows));
      }
      return bytes.toByteArray();
    } catch (IOException ex) {
      throw new IllegalStateException("Could not create XLSX workbook", ex);
    }
  }

  private static String contentTypes(int count) {
    StringBuilder xml =
        new StringBuilder(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Types"
                + " xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default"
                + " Extension=\"rels\""
                + " ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default"
                + " Extension=\"xml\" ContentType=\"application/xml\"/><Override"
                + " PartName=\"/xl/workbook.xml\""
                + " ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override"
                + " PartName=\"/xl/styles.xml\""
                + " ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
    for (int i = 1; i <= count; i++)
      xml.append("<Override PartName=\"/xl/worksheets/sheet")
          .append(i)
          .append(
              ".xml\""
                  + " ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
    return xml.append("</Types>").toString();
  }

  private static String workbook(Map<String, List<List<?>>> sheets) {
    StringBuilder xml =
        new StringBuilder(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?><workbook"
                + " xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\""
                + " xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>");
    int i = 1;
    for (String name : sheets.keySet())
      xml.append("<sheet name=\"")
          .append(escape(sheetName(name)))
          .append("\" sheetId=\"")
          .append(i)
          .append("\" r:id=\"rId")
          .append(i++)
          .append("\"/>");
    return xml.append("</sheets></workbook>").toString();
  }

  private static String workbookRels(int count) {
    StringBuilder xml =
        new StringBuilder(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Relationships"
                + " xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
    for (int i = 1; i <= count; i++)
      xml.append("<Relationship Id=\"rId")
          .append(i)
          .append(
              "\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\""
                  + " Target=\"worksheets/sheet")
          .append(i)
          .append(".xml\"/>");
    xml.append(
        "<Relationship Id=\"rIdStyles\""
            + " Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\""
            + " Target=\"styles.xml\"/>");
    return xml.append("</Relationships>").toString();
  }

  /** Style s=1: bold header font with a light grey fill; style 0 stays the default. */
  private static String styles() {
    return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
        + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
        + "<fonts count=\"2\">"
        + "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
        + "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font>"
        + "</fonts>"
        + "<fills count=\"3\">"
        + "<fill><patternFill patternType=\"none\"/></fill>"
        + "<fill><patternFill patternType=\"gray125\"/></fill>"
        + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFD9D9D9\"/>"
        + "<bgColor indexed=\"64\"/></patternFill></fill>"
        + "</fills>"
        + "<borders count=\"1\"><border/></borders>"
        + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
        + "<cellXfs count=\"2\">"
        + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
        + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>"
        + "</cellXfs>"
        + "</styleSheet>";
  }

  private static String worksheet(List<List<?>> rows) {
    StringBuilder xml =
        new StringBuilder(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?><worksheet"
                + " xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
    xml.append("<sheetViews><sheetView workbookViewId=\"0\">")
        .append("<pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/>")
        .append("</sheetView></sheetViews>");
    int columnCount = 1;
    for (List<?> row : rows) columnCount = Math.max(columnCount, row.size());
    xml.append("<cols>");
    for (int c = 0; c < columnCount; c++) {
      int width = 10;
      for (List<?> row : rows) {
        if (c >= row.size() || row.get(c) == null) continue;
        // Vietnamese/CJK glyphs render wider than the raw character count.
        int length = row.get(c).toString().length();
        width = Math.max(width, Math.min(60, Math.round(length * 1.4f) + 3));
      }
      xml.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1)
          .append("\" width=\"").append(width).append("\" customWidth=\"1\"/>");
    }
    xml.append("</cols><sheetData>");
    for (int r = 0; r < rows.size(); r++) {
      xml.append("<row r=\"").append(r + 1).append("\">");
      List<?> row = rows.get(r);
      for (int c = 0; c < row.size(); c++) {
        Object v = row.get(c);
        if (v == null) continue;
        String ref = column(c + 1) + (r + 1);
        String style = r == 0 ? " s=\"1\"" : "";
        if (r > 0 && v instanceof Number n && Double.isFinite(n.doubleValue()))
          xml.append("<c r=\"").append(ref).append("\"").append(style)
              .append("><v>").append(n).append("</v></c>");
        else
          xml.append("<c r=\"")
              .append(ref)
              .append("\"")
              .append(style)
              .append(" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
              .append(escape(v.toString()))
              .append("</t></is></c>");
      }
      xml.append("</row>");
    }
    return xml.append("</sheetData></worksheet>").toString();
  }

  private static String sheetName(String name) {
    String cleaned = (name == null ? "Data" : name).replaceAll("[\\\\/?*:\\[\\]]", "_");
    return cleaned.length() > 31 ? cleaned.substring(0, 31) : cleaned;
  }

  private static String column(int value) {
    StringBuilder s = new StringBuilder();
    while (value > 0) {
      int r = (value - 1) % 26;
      s.insert(0, (char) ('A' + r));
      value = (value - 1) / 26;
    }
    return s.toString();
  }

  private static String escape(String value) {
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;");
  }

  private static void entry(ZipOutputStream zip, String name, String content) throws IOException {
    zip.putNextEntry(new ZipEntry(name));
    zip.write(content.getBytes(StandardCharsets.UTF_8));
    zip.closeEntry();
  }
}
