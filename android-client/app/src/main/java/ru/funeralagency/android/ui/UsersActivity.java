package ru.funeralagency.android.ui;

import android.os.Bundle;
import android.widget.*;

import ru.funeralagency.android.model.Models.User;
import ru.funeralagency.android.net.Http;
import ru.funeralagency.android.util.Display;

import java.util.*;

public final class UsersActivity extends Screen {
    private int page;

    @Override
    protected boolean hasRequiredRole(User user) {
        return user.isAdmin();
    }

    @Override
    protected void showScreen(Bundle state) {
        setTitle("Пользователи");
        refresh();
    }

    private void refresh() {
        load(
                api.users(page, 20),
                data -> {
                    content.removeAllViews();
                    button(content, "Создать пользователя", () -> edit(null));
                    if (data.content.isEmpty()) label(content, "Пользователи не найдены");
                    for (User row : data.content) {
                        heading(content, row.getName());
                        label(
                                content,
                                row.getLogin()
                                        + " · "
                                        + Display.roles(row.getRoles())
                                        + "\n"
                                        + (row.isEnabled() ? "Включён" : "Отключён"));
                        button(content, "Изменить роли", () -> edit(row));
                        button(
                                content,
                                row.isEnabled() ? "Отключить" : "Включить",
                                () -> changeEnabled(row));
                        button(content, "Сбросить пароль", () -> reset(row));
                    }
                    pages(
                            page,
                            data.totalPages,
                            n -> {
                                page = n;
                                refresh();
                            });
                },
                this::refresh);
    }

    private void changeEnabled(User user) {
        confirm(
                "Изменить доступ для " + user.getLogin() + "?",
                () ->
                        runTask(
                                () -> {
                                    if (user.isEnabled()) {
                                        return Http.read(api.disableUser(user.getUuid()));
                                    }
                                    return Http.read(api.enableUser(user.getUuid()));
                                },
                                this::afterChange));
    }

    private void afterChange(User changed) {
        if (changed.getUuid().equals(user().getUuid())) {
            if (!changed.isEnabled() || changed.isPasswordChangeRequired()) {
                logout();
                return;
            }
            net.session.profile(net.session.ticket().generation(), changed);
            if (!changed.isAdmin()) {
                home();
                return;
            }
        }
        refresh();
    }

    private void edit(User row) {
        LinearLayout panel = panel();
        EditText login = row == null ? field(panel, "Логин", "") : null;
        EditText name = row == null ? field(panel, "Имя", "") : null;
        EditText password = row == null ? secret(panel, "Временный пароль") : null;
        List<CheckBox> roles = new ArrayList<>();
        for (String role : Arrays.asList("VIEWER", "MANAGER", "ADMIN")) {
            boolean checked = row == null ? role.equals("VIEWER") : row.getRoles().contains(role);
            CheckBox box = check(panel, Display.role(role), checked);
            box.setTag(role);
            roles.add(box);
        }
        dialog(
                row == null ? "Создание пользователя" : "Роли " + row.getLogin(),
                panel,
                () -> {
                    Map<String, Object> fields = new HashMap<>();
                    List<String> chosen = new ArrayList<>();
                    for (CheckBox box : roles)
                        if (box.isChecked()) chosen.add((String) box.getTag());
                    if (chosen.isEmpty())
                        throw new IllegalArgumentException("Выберите хотя бы одну роль");
                    fields.put("roles", chosen);
                    if (row == null) {
                        if (value(login).isEmpty() || value(name).isEmpty())
                            throw new IllegalArgumentException("Укажите логин и имя");
                        fields.put("login", value(login));
                        fields.put("name", value(name));
                        fields.put("temporaryPassword", temporary(password));
                    }
                    runTask(
                            () ->
                                    Http.read(
                                            row == null
                                                    ? api.createUser(fields)
                                                    : api.roles(row.getUuid(), fields)),
                            this::afterChange);
                });
    }

    private String temporary(EditText field) {
        String pass = field.getText().toString();
        if (!Display.validPassword(pass))
            throw new IllegalArgumentException(
                    "Пароль: минимум 8 символов, максимум 72 байта UTF-8");
        return pass;
    }

    private void reset(User row) {
        LinearLayout panel = panel();
        EditText pass = secret(panel, "Новый временный пароль");
        dialog(
                "Сброс пароля " + row.getLogin(),
                panel,
                () -> {
                    Map<String, String> fields =
                            Collections.singletonMap("temporaryPassword", temporary(pass));
                    runTask(() -> Http.read(api.reset(row.getUuid(), fields)), this::afterChange);
                });
    }
}
