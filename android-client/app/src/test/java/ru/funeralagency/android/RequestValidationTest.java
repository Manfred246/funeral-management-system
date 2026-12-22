package ru.funeralagency.android;

import static org.junit.Assert.*;

import org.junit.Test;

import ru.funeralagency.android.model.Models.RequestWrite;
import ru.funeralagency.android.util.RequestValidation;

import java.time.LocalDate;

public class RequestValidationTest {
    @Test
    public void unchangedPastDateIsAllowedButNewPastDateIsRejected() {
        RequestWrite fields = new RequestWrite();
        fields.deceasedFullName = "Тестовая заявка";
        fields.ceremonyDate = LocalDate.now().minusDays(2).toString();

        RequestValidation.validate(fields, fields.ceremonyDate);
        assertThrows(
                IllegalArgumentException.class, () -> RequestValidation.validate(fields, null));
    }

    @Test
    public void blankNameAndInvalidDateAreRejected() {
        RequestWrite fields = new RequestWrite();
        fields.deceasedFullName = " ";
        fields.ceremonyDate = LocalDate.now().toString();
        assertThrows(
                IllegalArgumentException.class, () -> RequestValidation.validate(fields, null));

        fields.deceasedFullName = "Тестовая заявка";
        fields.ceremonyDate = "2026-02-30";
        assertThrows(
                IllegalArgumentException.class, () -> RequestValidation.validate(fields, null));
    }
}
