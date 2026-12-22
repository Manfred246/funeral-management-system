package ru.funeralagency.android.ui;

import android.os.Bundle;
import android.widget.*;

import ru.funeralagency.android.model.Models.*;
import ru.funeralagency.android.util.Display;

public final class AuditActivity extends Screen {
    private String search = "";
    private EditText query;
    private LinearLayout results;
    private int page;

    @Override
    protected boolean hasRequiredRole(User user) {
        return user.isAdmin();
    }

    @Override
    protected void showScreen(Bundle state) {
        setTitle("Аудит");
        query = field(content, "Поиск по событиям", "");
        button(
                content,
                "Найти",
                () -> {
                    search = value(query);
                    page = 0;
                    refresh();
                });
        results = panel();
        content.addView(results);
        refresh();
    }

    private void refresh() {
        load(
                api.audit(search, page, 20),
                data -> {
                    results.removeAllViews();
                    if (data.content.isEmpty()) label(results, "События не найдены");
                    for (Event event : data.content) {
                        heading(results, event.eventType + " · " + Display.date(event.timestamp));
                        label(
                                results,
                                "Пользователь: "
                                        + (event.userId == null ? "система" : event.userId)
                                        + "\nСущность: "
                                        + event.entityType
                                        + (event.entityUuid == null ? "" : " " + event.entityUuid)
                                        + "\n"
                                        + event.description
                                        + "\nКод запроса: "
                                        + (event.correlationId == null
                                                ? "—"
                                                : event.correlationId));
                    }
                    label(
                            results,
                            "Страница "
                                    + (data.totalPages == 0 ? 0 : page + 1)
                                    + " из "
                                    + data.totalPages);
                    if (page > 0)
                        button(
                                results,
                                "Предыдущая",
                                () -> {
                                    page--;
                                    refresh();
                                });
                    if (page + 1 < data.totalPages)
                        button(
                                results,
                                "Следующая",
                                () -> {
                                    page++;
                                    refresh();
                                });
                },
                this::refresh);
    }
}
