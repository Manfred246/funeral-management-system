package ru.funeralagency.android.ui;

import android.os.Bundle;
import android.widget.*;

import ru.funeralagency.android.model.Models.*;
import ru.funeralagency.android.net.Http;
import ru.funeralagency.android.util.Display;

import java.util.*;

public final class RequestDetailActivity extends Screen {
    private String uuid;
    private Request request;
    private String client;

    @Override
    protected void showScreen(Bundle state) {
        uuid = getIntent().getStringExtra("uuid");
        setTitle("Карточка заявки");
        refresh();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        if (user() != null && !busy) refresh();
    }

    private void refresh() {
        runTask(
                () -> {
                    request = Http.read(api.request(uuid));
                    client = "Клиент №" + request.clientId;
                    for (Client entry : Http.read(api.clients()))
                        if (entry.id == request.clientId) client = entry.fullName;
                    return Http.read(api.notes(uuid));
                },
                this::show,
                ex -> retry(ex, this::refresh));
    }

    private void show(List<Note> notes) {
        content.removeAllViews();
        heading(content, request.requestCode + (request.archived ? " · Архив" : ""));
        List<String> names = new ArrayList<>();
        for (Tag tag : request.tags) names.add(tag.name);
        label(
                content,
                "Клиент: "
                        + client
                        + "\nФИО умершего: "
                        + request.deceasedFullName
                        + "\nЦеремония: "
                        + Display.date(request.ceremonyDate)
                        + " · "
                        + request.ceremonyType.name
                        + "\nСтатус: "
                        + Display.status(request.status)
                        + "\nСтоимость: "
                        + Display.money(request.price)
                        + "\nСрочная: "
                        + (request.urgent ? "да" : "нет")
                        + "\nПриоритет: "
                        + request.priority
                        + "\nКомментарий: "
                        + (request.comment == null ? "—" : request.comment)
                        + "\nТеги: "
                        + (names.isEmpty() ? "—" : String.join(", ", names))
                        + "\nСоздана: "
                        + Display.date(request.createdAt)
                        + "\nИзменена: "
                        + Display.date(request.updatedAt));
        if (user().canEditRequests() && !request.archived) {
            button(content, "Редактировать", () -> requestScreen(RequestFormActivity.class, uuid));
            button(
                    content,
                    "Архивировать",
                    () ->
                            confirm(
                                    "Перенести заявку в архив?",
                                    () ->
                                            runTask(
                                                    () -> Http.read(api.archive(uuid)),
                                                    ok -> refresh())));
        }
        if (user().canEditRequests() && request.archived)
            button(
                    content,
                    "Восстановить",
                    () -> runTask(() -> Http.read(api.restore(uuid)), ok -> refresh()));
        if (user().isAdmin() && request.archived)
            button(content, "Удалить окончательно", this::delete);
        heading(content, "Заметки");
        if (notes.isEmpty()) label(content, "Заметок пока нет");
        for (Note note : notes) {
            label(
                    content,
                    (note.pinned ? "Закреплена · " : "")
                            + note.authorName
                            + " · "
                            + Display.date(note.createdAt)
                            + "\n"
                            + note.text
                            + "\nИзменена: "
                            + Display.date(note.updatedAt));
            if (user().canEditRequests() && !request.archived) {
                button(content, "Изменить заметку", () -> noteDialog(note));
                button(
                        content,
                        "Удалить заметку",
                        () ->
                                confirm(
                                        "Удалить заметку?",
                                        () ->
                                                runTask(
                                                        () ->
                                                                Http.read(
                                                                        api.deleteNote(
                                                                                uuid, note.uuid)),
                                                        ok -> refresh())));
            }
        }
        if (user().canEditRequests() && !request.archived)
            button(content, "Добавить заметку", () -> noteDialog(null));
    }

    private void delete() {
        confirm(
                "Окончательно удалить архивную заявку " + request.requestCode + "?",
                () ->
                        runTask(
                                () -> {
                                    if (!user().isAdmin() || !Http.read(api.request(uuid)).archived)
                                        throw new IllegalArgumentException(
                                                "Удалять можно только архивную заявку");
                                    return Http.read(api.delete(uuid));
                                },
                                ok -> finish()));
    }

    private void noteDialog(Note note) {
        LinearLayout panel = panel();
        EditText text = field(panel, "Текст заметки", note == null ? "" : note.text);
        text.setSingleLine(false);
        CheckBox pinned = check(panel, "Закрепить", note != null && note.pinned);
        dialog(
                "Заметка",
                panel,
                () -> {
                    String value = value(text);
                    if (value.isEmpty())
                        throw new IllegalArgumentException("Введите текст заметки");
                    Map<String, Object> fields = new HashMap<>();
                    fields.put("text", value);
                    fields.put("pinned", pinned.isChecked());
                    runTask(
                            () ->
                                    Http.read(
                                            note == null
                                                    ? api.addNote(uuid, fields)
                                                    : api.editNote(uuid, note.uuid, fields)),
                            ok -> refresh());
                });
    }
}
