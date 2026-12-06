package service;

import model.Contact;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/* Описание (2026): модульные тесты выгрузки в CSV: заголовок, BOM для Excel, кавычки по RFC 4180 и защита от
 * CSV-инъекций (формулы Excel в данных). */
class CsvExporterTest {

    private static final String HEADER =
            "id,firstName,lastName,email,phone,organization,tags,lastInteraction,notes";

    @Test
    void emptyListGivesTheHeaderOnly() {
        assertEquals("\uFEFF" + HEADER + "\r\n", CsvExporter.toCsv(Collections.emptyList()));
    }

    @Test
    void oneContactIsOneLine() {
        Contact contact = new Contact("Анна", "Иванова", "anna@example.com", "+375 29 111-22-33", "Clinic");
        contact.setId(3L);
        contact.setTags(new TreeSet<>(Arrays.asList("doctor", "family")));

        String csv = CsvExporter.toCsv(Collections.singletonList(contact));

        assertTrue(csv.endsWith("\r\n3,Анна,Иванова,anna@example.com,+375 29 111-22-33,Clinic,doctor; family,,\r\n"),
                csv);
    }

    @Test
    void commasQuotesAndLineBreaksAreQuoted() {
        assertEquals("\"Smith, John\"", CsvExporter.cell("Smith, John"));
        assertEquals("\"He said \"\"hi\"\"\"", CsvExporter.cell("He said \"hi\""));
        assertEquals("\"line 1\nline 2\"", CsvExporter.cell("line 1\nline 2"));
        assertEquals("", CsvExporter.cell(null));
        assertEquals("plain", CsvExporter.cell("plain"));
    }

    @Test
    void formulasBecomePlainText() {
        // the apostrophe first, then the quotes of RFC 4180 (the value has quotes inside)
        assertEquals("\"'=HYPERLINK(\"\"x\"\")\"", CsvExporter.cell("=HYPERLINK(\"x\")"));
        assertEquals("'@SUM(A1)", CsvExporter.cell("@SUM(A1)"));
        assertEquals("'-cmd", CsvExporter.cell("-cmd"));
        assertEquals("'+", CsvExporter.cell("+"));
        // a phone number and a negative number are not formulas
        assertEquals("+375 29 111-22-33", CsvExporter.cell("+375 29 111-22-33"));
        assertEquals("-5", CsvExporter.cell("-5"));
    }
}
