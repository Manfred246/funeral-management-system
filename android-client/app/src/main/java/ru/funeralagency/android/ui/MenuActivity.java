package ru.funeralagency.android.ui;

import android.os.Bundle;

import ru.funeralagency.android.util.Display;

public final class MenuActivity extends Screen {
    @Override
    protected void showScreen(Bundle state) {
        setTitle("Ритуальное агентство");
        heading(content, user().getName());
        label(content, user().getLogin() + " · " + Display.roles(user().getRoles()));
        button(content, "Заявки", () -> go(RequestsActivity.class));
        button(content, "Аналитика", () -> go(AnalyticsActivity.class));
        button(content, "Типы церемоний", () -> go(TypesActivity.class));
        if (user().isAdmin()) {
            button(content, "Пользователи", () -> go(UsersActivity.class));
            button(content, "Аудит", () -> go(AuditActivity.class));
        }
        button(content, "Сменить пароль", () -> go(PasswordActivity.class));
        button(content, "Выйти", this::logout);
    }
}
