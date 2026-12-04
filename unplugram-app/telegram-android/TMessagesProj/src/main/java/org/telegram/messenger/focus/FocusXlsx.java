package org.telegram.messenger.focus;

import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Small streaming OOXML writer for the phone; no network service or desktop dependency. */
public final class FocusXlsx {
    private FocusXlsx() { }
    private static final String NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static void part(ZipOutputStream zip, String name, String xml) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(xml.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
    private static String xml(String source) {
        String escaped = source.replaceAll("(_x[0-9a-fA-F]{4}_)", "_x005F$1");
        StringBuilder out = new StringBuilder();
        for (int offset = 0; offset < escaped.length();) {
            int code = escaped.codePointAt(offset);
            offset += Character.charCount(code);
            if (!(code == 9 || code == 10 || code == 13 || code >= 32 && code <= 0xd7ff
                    || code >= 0xe000 && code <= 0xfffd || code >= 0x10000 && code <= 0x10ffff)) continue;
            if (code == '&') out.append("&amp;");
            else if (code == '<') out.append("&lt;");
            else if (code == '>') out.append("&gt;");
            else if (code == '"') out.append("&quot;");
            else out.appendCodePoint(code);
        }
        return out.toString();
    }
    private static String text(String address, int style, String value) {
        return "<c r=\"" + address + "\" s=\"" + style + "\" t=\"inlineStr\"><is><t xml:space=\"preserve\">"
                + xml(value) + "</t></is></c>";
    }
    public static double excelDate(FocusVisit row) { return 25569d + (row.timestamp + row.offsetMinutes * 60_000L) / 86_400_000d; }
    public static String zone(FocusVisit row) {
        int minutes = Math.abs(row.offsetMinutes);
        return row.zone + String.format(Locale.US, " (UTC%s%02d:%02d)", row.offsetMinutes < 0 ? "-" : "+", minutes / 60, minutes % 60);
    }
    public static void write(OutputStream output, Iterable<FocusVisit> records, int count) throws IOException {
        if (count < 0 || count > 1_048_573) throw new IOException("Too many rows for one Excel sheet");
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            part(zip, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/><Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/></Types>");
            part(zip, "_rels/.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            part(zip, "xl/workbook.xml", "<workbook xmlns=\"" + NS + "\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Цели входа\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            part(zip, "xl/_rels/workbook.xml.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/><Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>");
            part(zip, "xl/styles.xml", "<styleSheet xmlns=\"" + NS + "\"><numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"dd.mm.yyyy hh:mm:ss\"/></numFmts>"
                    + "<fonts count=\"3\"><font><sz val=\"11\"/><color rgb=\"FF111111\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"11\"/><color rgb=\"FFFAFAF7\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"17\"/><color rgb=\"FFFAFAF7\"/><name val=\"Calibri\"/></font></fonts>"
                    + "<fills count=\"4\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF101114\"/><bgColor indexed=\"64\"/></patternFill></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFF5F5F5\"/><bgColor indexed=\"64\"/></patternFill></fill></fills>"
                    + "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                    + "<cellXfs count=\"6\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/><xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyAlignment=\"1\"><alignment vertical=\"center\" wrapText=\"1\"/></xf><xf numFmtId=\"0\" fontId=\"2\" fillId=\"2\" borderId=\"0\" xfId=\"0\"/>"
                    + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"><alignment vertical=\"top\"/></xf>"
                    + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"><alignment vertical=\"top\" wrapText=\"1\"/></xf>"
                    + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"0\" xfId=\"0\"><alignment vertical=\"center\" wrapText=\"1\"/></xf></cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>");
            zip.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
            Writer writer = new OutputStreamWriter(zip, StandardCharsets.UTF_8);
            writer.write("<worksheet xmlns=\"" + NS + "\"><dimension ref=\"A1:C" + (count + 3) + "\"/><sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"3\" topLeftCell=\"A4\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><cols><col min=\"1\" max=\"1\" width=\"25\" customWidth=\"1\"/><col min=\"2\" max=\"2\" width=\"75\" customWidth=\"1\"/><col min=\"3\" max=\"3\" width=\"38\" customWidth=\"1\"/></cols><sheetData>");
            writer.write("<row r=\"1\" ht=\"28\" customHeight=\"1\">" + text("A1", 2, "Eclipse — цели входа") + "</row>");
            writer.write("<row r=\"2\" ht=\"30\" customHeight=\"1\">" + text("A2", 5, "Подтверждённые цели. Даты указаны по времени телефона на момент записи. Записей: " + count) + "</row>");
            writer.write("<row r=\"3\" ht=\"27\" customHeight=\"1\">" + text("A3", 1, "Дата и время") + text("B3", 1, "Цель входа") + text("C3", 1, "Часовой пояс") + "</row>");
            int rowNumber = 4;
            for (FocusVisit record : records) {
                int units = 0;
                for (int at = 0; at < record.purpose.length();) {
                    int code = record.purpose.codePointAt(at);
                    at += Character.charCount(code);
                    units += code >= 0x2e80 || code == 'W' || code == 'M' ? 2 : 1;
                }
                int height = Math.max(40, ((units + 59) / 60) * 15 + 16);
                writer.write("<row r=\"" + rowNumber + "\" ht=\"" + height + "\" customHeight=\"1\"><c r=\"A" + rowNumber + "\" s=\"3\"><v>" + Double.toString(excelDate(record)) + "</v></c>"
                        + text("B" + rowNumber, 4, record.purpose) + text("C" + rowNumber, 4, zone(record)) + "</row>");
                rowNumber++;
            }
            if (rowNumber != count + 4) throw new IOException("History changed during export");
            writer.write("</sheetData><autoFilter ref=\"A3:C" + (count + 3) + "\"/><mergeCells count=\"2\"><mergeCell ref=\"A1:C1\"/><mergeCell ref=\"A2:C2\"/></mergeCells><pageMargins left=\"0.3\" right=\"0.3\" top=\"0.5\" bottom=\"0.5\" header=\"0.2\" footer=\"0.2\"/><pageSetup orientation=\"landscape\" paperSize=\"9\" fitToWidth=\"1\" fitToHeight=\"0\"/></worksheet>");
            writer.flush();
            zip.closeEntry();
        }
    }
}
