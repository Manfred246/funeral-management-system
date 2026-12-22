package ru.funeralagency.android;

import static org.junit.Assert.*;

import com.google.gson.Gson;

import org.junit.Test;

import ru.funeralagency.android.model.Models.*;
import ru.funeralagency.android.util.Display;

import java.math.BigDecimal;

public class RulesTest {
    @Test
    public void passwordHasUtf8ByteBoundary() {
        assertTrue(Display.validPassword("я".repeat(36)));
        assertFalse(Display.validPassword("я".repeat(37)));
        assertFalse(Display.validPassword(" ".repeat(8)));
        assertFalse(Display.validPassword("a".repeat(7)));
        assertTrue(Display.validPassword("a".repeat(72)));
        assertFalse(Display.validPassword("a".repeat(73)));
    }

    @Test
    public void pricesKeepKopecksAndRejectInvalidValues() {
        assertEquals(new BigDecimal("12.30"), Display.price("12,30"));
        for (String invalid : new String[] {"-1", "12.345", "NaN", "10000000000"}) {
            assertThrows(IllegalArgumentException.class, () -> Display.price(invalid));
        }
    }

    @Test
    public void allStatusesHaveRussianNames() {
        assertEquals("Новая", Display.status("NEW"));
        assertEquals("Подтверждена", Display.status("CONFIRMED"));
        assertEquals("В процессе", Display.status("IN_PROGRESS"));
        assertEquals("Завершена", Display.status("COMPLETED"));
        assertEquals("Отменена", Display.status("CANCELLED"));
        assertFalse(Display.transition("NEW", "COMPLETED"));
    }

    @Test
    public void nativeClientTypeIsSent() {
        var json = new Gson().toJsonTree(new Login("synthetic", "x".repeat(8))).getAsJsonObject();
        assertEquals("NATIVE", json.get("clientType").getAsString());
        assertEquals("synthetic", json.get("login").getAsString());
    }

    @Test
    public void previewErrorsBlockApply() {
        Preview preview = new Preview();
        preview.validCount = 1;
        preview.errors = new java.util.ArrayList<>();
        assertTrue(preview.canApply());
        preview.errorCount = 1;
        assertFalse(preview.canApply());
        preview.errorCount = 0;
        preview.errors.add(new RowError());
        assertFalse(preview.canApply());
    }
}
