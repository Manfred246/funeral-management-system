package ru.funeralagency.android.ui;

import android.os.Bundle;

import ru.funeralagency.android.model.Models.*;
import ru.funeralagency.android.util.Display;

public final class AnalyticsActivity extends Screen {
    @Override
    protected void showScreen(Bundle state) {
        setTitle("Аналитика");
        load(api.analytics(), this::show, () -> showScreen(null));
    }

    private void show(Summary data) {
        content.removeAllViews();
        heading(content, "Заявки");
        label(
                content,
                "Всего: "
                        + data.totalRequests
                        + "\nАктивных: "
                        + data.activeRequests
                        + "\nВ архиве: "
                        + data.archivedRequests
                        + "\nСрочных: "
                        + data.urgentRequests
                        + "\nСредняя стоимость: "
                        + Display.money(data.averagePrice));
        heading(content, "Типы церемоний");
        for (Group g : data.byCeremonyType) label(content, g.name + " · " + g.count);
        heading(content, "Статусы");
        for (Group g : data.byStatus) label(content, Display.status(g.status) + " · " + g.count);
        heading(content, "Приоритет");
        for (Group g : data.byPriority) label(content, g.priority + " · " + g.count);
    }
}
