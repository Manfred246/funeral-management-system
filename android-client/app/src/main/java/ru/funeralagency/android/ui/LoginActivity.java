package ru.funeralagency.android.ui;

import android.os.Bundle;
import android.widget.EditText;

public final class LoginActivity extends Screen {
    @Override
    protected boolean requiresAuthentication() {
        return false;
    }

    @Override
    protected void showScreen(Bundle state) {
        setTitle("Вход");
        if (user() != null) {
            home();
            return;
        }
        EditText login = field(content, "Логин", "");
        EditText password = secret(content, "Пароль");
        button(
                content,
                "Войти",
                () -> {
                    String name = value(login), pass = password.getText().toString();
                    if (name.isEmpty() || pass.isEmpty()) {
                        message("Введите логин и пароль");
                        return;
                    }
                    password.setText("");
                    runTask(
                            () -> {
                                net.login(name, pass);
                                return true;
                            },
                            ok -> home());
                });
        runTask(
                net::restore,
                restored -> {
                    if (restored) home();
                });
    }
}
