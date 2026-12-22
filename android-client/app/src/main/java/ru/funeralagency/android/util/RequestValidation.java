package ru.funeralagency.android.util;

import ru.funeralagency.android.model.Models.RequestWrite;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public final class RequestValidation {
    private RequestValidation() {}

    public static void validate(RequestWrite fields, String previousDate) {
        String fullName = fields.deceasedFullName;
        if (fullName == null || fullName.trim().isEmpty() || fullName.length() > 255) {
            throw new IllegalArgumentException("Введите ФИО длиной до 255 символов");
        }

        if (fields.ceremonyDate == null) {
            throw new IllegalArgumentException("Укажите дату церемонии");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(fields.ceremonyDate);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Введите дату в формате ГГГГ-ММ-ДД");
        }
        if (date.isBefore(LocalDate.now()) && !fields.ceremonyDate.equals(previousDate)) {
            throw new IllegalArgumentException("Новая дата церемонии не может быть в прошлом");
        }
    }
}
