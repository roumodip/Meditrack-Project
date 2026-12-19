package com.airtribe.meditrack.util;

import com.airtribe.meditrack.exception.InvalidDataException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringJoiner;

/** Encodes and decodes single-line CSV records, including commas and doubled quotes. */
public final class CSVUtil {
    private CSVUtil() { }

    public static String row(Object... fields) {
        StringJoiner line = new StringJoiner(",");
        for (Object field : fields) {
            String value = Validator.required(field, "Field").toString();
            if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
                throw new InvalidDataException("Multiline CSV fields are unsupported.");
            }
            if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0) {
                value = "\"" + value.replace("\"", "\"\"") + "\"";
            }
            line.add(value);
        }
        return line.toString();
    }

    public static List<String> parse(String line) {
        if (line.indexOf('"') < 0) {
            // A negative limit preserves empty trailing columns, which split(",") drops.
            return Arrays.asList(line.endsWith(",") ? line.split(",", -1) : line.split(","));
        }
        List<String> fields = new ArrayList<>();
        int i = 0;
        while (true) {
            StringBuilder field = new StringBuilder();
            if (i < line.length() && line.charAt(i) == '"') {
                i++;
                while (true) {
                    if (i == line.length()) {
                        throw new InvalidDataException("Unclosed CSV quote.");
                    }
                    char c = line.charAt(i++);
                    if (c == '"') {
                        if (i == line.length() || line.charAt(i) != '"') {
                            break;
                        }
                        i++;
                    }
                    field.append(c);
                }
            } else {
                while (i < line.length() && line.charAt(i) != ',') {
                    if (line.charAt(i) == '"') {
                        throw new InvalidDataException("Unexpected quote in CSV field.");
                    }
                    field.append(line.charAt(i++));
                }
            }
            fields.add(field.toString());
            if (i == line.length()) {
                return fields;
            }
            if (line.charAt(i++) != ',') {
                throw new InvalidDataException("Expected a comma after quoted field.");
            }
        }
    }
}
