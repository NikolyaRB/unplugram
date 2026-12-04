import org.telegram.messenger.focus.FocusVisit;
import org.telegram.messenger.focus.FocusXlsx;
import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;

/** Runs the phone's actual OOXML writer, including XML escaping and non-formula text. */
public class FocusXlsxTest {
    public static void main(String[] args) throws Exception {
        List<FocusVisit> records = Arrays.asList(
                new FocusVisit(1, Instant.parse("2026-11-23T00:00:05Z").toEpochMilli(), "Проверить <договор> & ответить 🙂", "Europe/Moscow", 180),
                new FocusVisit(2, Instant.parse("2026-11-23T00:02:10Z").toEpochMilli(), "=HYPERLINK(\"https://example.test\", \"текст\")", "UTC", 0),
                new FocusVisit(3, Instant.parse("2026-11-23T00:03:00Z").toEpochMilli(), new String(new char[200]).replace('\0', 'Ш'), "Europe/Moscow", 180));
        Path output = Paths.get(args[0]);
        Files.createDirectories(output.getParent());
        try (OutputStream stream = Files.newOutputStream(output)) { FocusXlsx.write(stream, records, records.size()); }
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        int parts = 0;
        try (ZipFile zip = new ZipFile(output.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                try (InputStream stream = zip.getInputStream(entry)) { factory.newDocumentBuilder().parse(stream); parts++; }
            }
            String sheet;
            try (InputStream in = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml"))) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) != -1) bytes.write(buffer, 0, n);
                sheet = new String(bytes.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
            }
            if (sheet.contains("<f>") || !sheet.contains("&lt;договор&gt; &amp;") || !sheet.contains("ySplit=\"3\"")) throw new AssertionError("Unsafe or incomplete worksheet");
        }
        System.out.println("PASS: phone XLSX writer; " + parts + " well-formed OOXML parts; " + output);
    }
}
