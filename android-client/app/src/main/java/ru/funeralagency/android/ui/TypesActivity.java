package ru.funeralagency.android.ui;

import android.os.Bundle;
import android.widget.*;

import ru.funeralagency.android.model.Models.Ceremony;
import ru.funeralagency.android.net.Http;

import java.util.*;

public final class TypesActivity extends Screen {
    @Override
    protected void showScreen(Bundle state) {
        setTitle("Типы церемоний");
        refresh();
    }

    private void refresh() {
        load(
                api.types(),
                types -> {
                    content.removeAllViews();
                    if (user().isAdmin()) button(content, "Создать тип", () -> edit(null));
                    if (types.isEmpty()) label(content, "Типов церемоний пока нет");
                    for (Ceremony t : types) {
                        heading(content, t.name);
                        label(content, t.code + " · " + (t.enabled ? "Включён" : "Отключён"));
                        if (user().isAdmin()) {
                            button(content, "Изменить название", () -> edit(t));
                            button(
                                    content,
                                    t.enabled ? "Отключить" : "Включить",
                                    () ->
                                            runTask(
                                                    () ->
                                                            Http.read(
                                                                    t.enabled
                                                                            ? api.disableType(t.id)
                                                                            : api.enableType(t.id)),
                                                    ok -> refresh()));
                        }
                    }
                },
                this::refresh);
    }

    private void edit(Ceremony type) {
        LinearLayout panel = panel();
        EditText code = type == null ? field(panel, "Код", "") : null;
        EditText name = field(panel, "Название", type == null ? "" : type.name);
        dialog(
                type == null ? "Новый тип" : "Название типа",
                panel,
                () -> {
                    Map<String, String> fields = new HashMap<>();
                    fields.put("name", value(name));
                    if (code != null) fields.put("code", value(code));
                    if (fields.containsValue(""))
                        throw new IllegalArgumentException("Заполните обязательные поля");
                    runTask(
                            () ->
                                    Http.read(
                                            type == null
                                                    ? api.createType(fields)
                                                    : api.renameType(type.id, fields)),
                            ok -> refresh());
                });
    }
}
