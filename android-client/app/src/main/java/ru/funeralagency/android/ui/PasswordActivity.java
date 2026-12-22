package ru.funeralagency.android.ui;

import android.os.Bundle;
import android.widget.EditText;

import ru.funeralagency.android.net.Http;
import ru.funeralagency.android.util.Display;

import java.util.HashMap;
import java.util.Map;

public final class PasswordActivity extends Screen {
    @Override
    protected boolean allowsTemporaryPassword() {
        return true;
    }

    @Override
    protected void showScreen(Bundle state) {
        setTitle("Смена пароля");
        if (user().isPasswordChangeRequired())
            label(content, "Для продолжения смените временный пароль");
        EditText old = secret(content, "Текущий пароль");
        EditText fresh = secret(content, "Новый пароль");
        EditText repeat = secret(content, "Подтверждение");
        button(
                content,
                "Сохранить пароль",
                () -> {
                    String next = fresh.getText().toString();
                    if (!Display.validPassword(next)) {
                        message("Минимум 8 символов, максимум 72 байта UTF-8");
                        return;
                    }
                    if (!next.contentEquals(repeat.getText())) {
                        message("Пароли не совпадают");
                        return;
                    }
                    Map<String, String> fields = new HashMap<>();
                    fields.put("currentPassword", old.getText().toString());
                    fields.put("newPassword", next);
                    long generation = net.session.ticket().generation();
                    runTask(
                            () -> {
                                Http.read(api.password(fields));
                                net.session.clear(generation);
                                return true;
                            },
                            ok -> root(LoginActivity.class));
                });
        button(content, "Выйти", this::logout);
    }
}
