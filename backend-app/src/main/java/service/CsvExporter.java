package service;

import model.Contact;

import java.time.LocalDate;
import java.util.List;

/* Описание (2026): Выгрузка контактов в CSV — резервная копия, которую открывает Excel или Google Sheets.
 * Чистая функция без Spring и базы: её проверяет обычный модульный тест. */
public final class CsvExporter {

    // a UTF-8 BOM: without it Excel opens the file as ANSI and Cyrillic names turn into garbage
    private static final String BOM = "\uFEFF";
    private static final String HEADER =
            "id,firstName,lastName,email,phone,organization,tags,lastInteraction,notes";

    private CsvExporter() {
    }

    public static String toCsv(List<Contact> contacts) {
        StringBuilder csv = new StringBuilder(BOM).append(HEADER).append("\r\n");
        for (Contact c : contacts) {
            csv.append(c.getId()).append(',')
                    .append(cell(c.getFirstName())).append(',')
                    .append(cell(c.getLastName())).append(',')
                    .append(cell(c.getEmail())).append(',')
                    .append(cell(c.getPhone())).append(',')
                    .append(cell(c.getOrganization())).append(',')
                    .append(cell(String.join("; ", c.getTags()))).append(',')
                    .append(cell(date(c.getLastInteraction()))).append(',')
                    .append(cell(c.getNotes())).append("\r\n");
        }
        return csv.toString();
    }

    // RFC 4180: a value with a comma, a quote or a line break goes in quotes, a quote inside is doubled.
    // CSV injection: a value that starts with = @ or a tab / CR is a formula for Excel ("=HYPERLINK(...)") -
    // a leading apostrophe makes it plain text. "+" and "-" only when a non-digit follows: a phone "+375..." stays.
    static String cell(String value) {
        if (value == null) {
            return "";
        }
        String text = value;
        if (isFormula(text)) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            text = "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    private static boolean isFormula(String text) {
        if (text.isEmpty()) {
            return false;
        }
        char first = text.charAt(0);
        if (first == '=' || first == '@' || first == '\t' || first == '\r') {
            return true;
        }
        return (first == '+' || first == '-') && (text.length() == 1 || !Character.isDigit(text.charAt(1)));
    }

    private static String date(LocalDate date) {
        return date == null ? null : date.toString();
    }
}
