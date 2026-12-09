package com.internlog.common;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;
import java.util.regex.Pattern;

public final class DateTimeUtils {
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern TIME = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private DateTimeUtils() {
    }

    public static String today(String zone) {
        return LocalDate.now(ZoneId.of(zone)).toString();
    }

    public static boolean isValidDate(String value) {
        if (value == null || !DATE.matcher(value).matches()) return false;
        try {
            LocalDate.parse(value);
            return true;
        } catch (RuntimeException error) {
            return false;
        }
    }

    public static boolean isValidTime(String value) {
        if (value == null || !TIME.matcher(value).matches()) return false;
        try {
            LocalTime.parse(value, TIME_FORMAT);
            return true;
        } catch (RuntimeException error) {
            return false;
        }
    }

    public static int timeToMinutes(String value) {
        LocalTime time = LocalTime.parse(value, TIME_FORMAT);
        return time.getHour() * 60 + time.getMinute();
    }

    public static String addDays(String date, int days) {
        return LocalDate.parse(date).plusDays(days).toString();
    }

    public static String weekStart(String date) {
        LocalDate value = LocalDate.parse(date);
        return value.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString();
    }

    public static String dayName(String date) {
        return LocalDate.parse(date)
                .getDayOfWeek()
                .getDisplayName(TextStyle.FULL, Locale.ENGLISH);
    }

    public static double minutesToHours(long minutes) {
        return Math.round((minutes / 60.0) * 100.0) / 100.0;
    }

    public static String nowIso() {
        return Instant.now().toString();
    }
}
