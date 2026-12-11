package com.example.dpd1;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Shared filename validation and date extraction for supported DPD1 formats. */
public final class Dpd1FileName {
    private static final String PREFIX = "[0-9]{2}DPD1[A-Za-z0-9]+";
    private static final Pattern NUMERIC = Pattern.compile(
            PREFIX + "\\.([0-9]{2})([0-9]{2})([0-9]{4})");
    private static final Pattern TEXT_MONTH = Pattern.compile(
            PREFIX + " +([0-9]{1,2}) *([A-Za-z]{3})(?: *([0-9]{4}))?");

    private Dpd1FileName() { }

    public static Optional<LocalDate> parseDate(String filename) {
        return parseDate(filename, LocalDate.now().getYear());
    }

    /** A filename without a year uses the supplied registration/preview year. */
    public static Optional<LocalDate> parseDate(String filename, int defaultYear) {
        if (filename == null || filename.length() > 64) return Optional.empty();
        Matcher match = NUMERIC.matcher(filename);
        try {
            int day, month, year;
            if (match.matches()) {
                day = Integer.parseInt(match.group(1));
                month = Integer.parseInt(match.group(2));
                year = Integer.parseInt(match.group(3));
            } else {
                match = TEXT_MONTH.matcher(filename);
                if (!match.matches()) return Optional.empty();
                day = Integer.parseInt(match.group(1));
                month = switch (match.group(2).toLowerCase(Locale.ROOT)) {
                    case "jan" -> 1;
                    case "feb" -> 2;
                    case "mar" -> 3;
                    case "apr" -> 4;
                    case "may" -> 5;
                    case "jun" -> 6;
                    case "jul" -> 7;
                    case "aug" -> 8;
                    case "sep" -> 9;
                    case "oct" -> 10;
                    case "nov" -> 11;
                    case "dec" -> 12;
                    default -> 0;
                };
                year = match.group(3) == null ? defaultYear : Integer.parseInt(match.group(3));
            }
            // Match the supported MySQL DATE range and reject impossible dates.
            if (year < 1000 || year > 9999) return Optional.empty();
            return Optional.of(LocalDate.of(year, month, day));
        } catch (DateTimeException invalid) {
            return Optional.empty();
        }
    }

    public static boolean isValid(String filename) {
        return parseDate(filename).isPresent();
    }

    /** Preserve the existing yyyyMMdd string in dpd1_account.file_date. */
    public static String accountDate(String filename) {
        return accountDate(filename, LocalDate.now().getYear());
    }

    public static String accountDate(String filename, int defaultYear) {
        return parseDate(filename, defaultYear)
                .orElseThrow(() -> new IllegalArgumentException("Invalid DPD1 filename/date"))
                .format(DateTimeFormatter.BASIC_ISO_DATE);
    }
}
