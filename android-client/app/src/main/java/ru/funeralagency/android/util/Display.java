package ru.funeralagency.android.util;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class Display {
    private Display() {}

    public static final String[] STATUSES = {
        "NEW", "CONFIRMED", "IN_PROGRESS", "COMPLETED", "CANCELLED"
    };

    public static String status(String value) {
        return switch (value) {
            case "NEW" -> "Новая";
            case "CONFIRMED" -> "Подтверждена";
            case "IN_PROGRESS" -> "В процессе";
            case "COMPLETED" -> "Завершена";
            case "CANCELLED" -> "Отменена";
            default -> value;
        };
    }

    public static String role(String role) {
        return switch (role) {
            case "VIEWER" -> "Наблюдатель";
            case "MANAGER" -> "Менеджер";
            case "ADMIN" -> "Администратор";
            default -> role;
        };
    }

    public static String roles(Set<String> roles) {
        List<String> names = new ArrayList<>();
        for (String role : roles) {
            names.add(role(role));
        }
        return String.join(", ", names);
    }

    public static boolean transition(String from, String to) {
        return !(from.equals("NEW") && to.equals("COMPLETED")
                || from.equals("COMPLETED") && to.equals("CANCELLED")
                || from.equals("CANCELLED") && to.equals("IN_PROGRESS"));
    }

    public static boolean validPassword(String value) {
        return value != null
                && value.length() >= 8
                && !value.codePoints().allMatch(Character::isWhitespace)
                && value.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public static BigDecimal price(String value) {
        try {
            BigDecimal price = new BigDecimal(value.trim().replace(',', '.'));
            if (price.signum() >= 0
                    && price.stripTrailingZeros().scale() <= 2
                    && price.compareTo(new BigDecimal("9999999999.99")) <= 0)
                return price.setScale(2);
        } catch (NumberFormatException ignored) {
            // Та же подсказка подходит и для пустого поля.
        }
        throw new IllegalArgumentException(
                "Введите цену от 0 до 9 999 999 999,99 с точностью до копейки");
    }

    public static String money(BigDecimal price) {
        return price == null
                ? "—"
                : NumberFormat.getCurrencyInstance(new Locale("ru", "RU")).format(price);
    }

    public static String date(String iso) {
        if (iso == null) return "—";
        if (iso.length() == 10)
            return LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        return LocalDateTime.parse(iso).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
    }
}
