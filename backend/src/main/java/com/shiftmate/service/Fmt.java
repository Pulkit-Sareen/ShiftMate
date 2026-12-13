package com.shiftmate.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formatting helpers for notification texts. */
public final class Fmt {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private Fmt() {
    }

    public static String when(LocalDateTime t) {
        return t == null ? "" : WHEN.format(t);
    }

    public static String time(LocalDateTime t) {
        return t == null ? "" : TIME.format(t);
    }

    public static String inr(BigDecimal amount) {
        if (amount == null) {
            return "₹0";
        }
        return "₹" + String.format(Locale.ENGLISH, "%,d", amount.setScale(0, RoundingMode.HALF_UP).longValue());
    }

    public static String truncate(String s, int max) {
        if (s == null || s.length() <= max) {
            return s;
        }
        return s.substring(0, max - 1) + "…";
    }
}
