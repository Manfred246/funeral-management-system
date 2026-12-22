package ru.funeralagency.android.ui;

import android.os.Bundle;
import android.widget.*;

import androidx.appcompat.app.AlertDialog;

import ru.funeralagency.android.model.Models.*;
import ru.funeralagency.android.net.Http;
import ru.funeralagency.android.net.RequestSaver;
import ru.funeralagency.android.util.*;

import java.util.*;

public final class RequestFormActivity extends Screen {
    private String uuid;
    private Lookups lookups;
    private Request original;
    private Spinner clients, ceremonies, statuses;
    private EditText deceased, date, price, comment;
    private CheckBox urgent;
    private LinearLayout tagPanel;
    private final Map<Long, CheckBox> boxes = new LinkedHashMap<>();
    private final List<String> statusCodes = new ArrayList<>();
    private RequestSaver requestSaver;

    @Override
    protected boolean hasRequiredRole(User user) {
        return user.canEditRequests();
    }

    @Override
    protected void showScreen(Bundle state) {
        uuid = getIntent().getStringExtra("uuid");
        loadRequest();
    }

    private void loadRequest() {
        setTitle(uuid == null ? "Создание заявки" : "Редактирование заявки");
        runTask(
                () -> {
                    lookups = new Lookups(api);
                    return uuid == null ? null : Http.read(api.request(uuid));
                },
                row -> {
                    original = row;
                    requestSaver = new RequestSaver(api);
                    if (row != null && row.archived) {
                        content.removeAllViews();
                        message("Заявка находится в архиве");
                        return;
                    }
                    showForm();
                },
                ex -> retry(ex, this::loadRequest));
    }

    private void showForm() {
        content.removeAllViews();
        if (lookups.clients.isEmpty()) {
            label(
                    content,
                    "Нет клиентов. Менеджер или администратор может добавить клиента через POST"
                            + " /api/clients (fullName, phone, email).");
            button(content, "Обновить", this::loadRequest);
            return;
        }
        List<Ceremony> available = new ArrayList<>();
        int clientIndex = 0;
        int typeIndex = 0;
        for (int i = 0; i < lookups.clients.size(); i++) {
            if (original != null && original.clientId == lookups.clients.get(i).id) {
                clientIndex = i;
            }
        }
        for (Ceremony ceremony : lookups.types) {
            boolean current = original != null && original.ceremonyType.id == ceremony.id;
            if (current) {
                typeIndex = available.size();
            }
            if (current || ceremony.enabled) {
                available.add(ceremony);
            }
        }
        if (available.isEmpty()) {
            message("Нет доступных типов церемоний. Обратитесь к администратору");
            return;
        }
        clients = select(content, "Клиент", lookups.clients, clientIndex);
        deceased =
                field(content, "ФИО умершего", original == null ? "" : original.deceasedFullName);
        date =
                field(
                        content,
                        "Дата церемонии (ГГГГ-ММ-ДД)",
                        original == null ? "" : original.ceremonyDate);
        ceremonies = select(content, "Тип церемонии", available, typeIndex);
        statusCodes.clear();
        List<String> labels = new ArrayList<>();
        for (String status : Display.STATUSES) {
            if (original == null
                    ? status.equals("NEW")
                    : Display.transition(original.status, status)) {
                statusCodes.add(status);
                labels.add(Display.status(status));
            }
        }
        statuses =
                select(
                        content,
                        "Статус",
                        labels,
                        original == null ? 0 : statusCodes.indexOf(original.status));
        statuses.setEnabled(original != null);
        price =
                field(
                        content,
                        "Стоимость, ₽",
                        original == null ? "" : original.price.toPlainString());
        price.setInputType(
                android.text.InputType.TYPE_CLASS_NUMBER
                        | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        urgent = check(content, "Срочная заявка", original != null && original.urgent);
        comment = field(content, "Комментарий", original == null ? "" : original.comment);
        heading(content, "Теги");
        tagPanel = new LinearLayout(this);
        tagPanel.setOrientation(LinearLayout.VERTICAL);
        content.addView(tagPanel);
        Set<Long> attachedTags = new HashSet<>();
        if (original != null) {
            for (Tag tag : original.tags) {
                attachedTags.add(tag.id);
            }
        }
        boxes.clear();
        for (Tag tag : lookups.tags) {
            addTagCheckbox(tag, attachedTags.contains(tag.id));
        }
        button(content, "Создать тег", this::createTag);
        button(content, "Сохранить заявку", this::saveRequest);
    }

    private void addTagCheckbox(Tag tag, boolean selected) {
        boxes.put(tag.id, check(tagPanel, tag.name, selected));
    }

    private void createTag() {
        LinearLayout panel = panel();
        EditText name = field(panel, "Название тега", "");
        dialog(
                "Новый тег",
                panel,
                () -> {
                    String text = value(name);
                    if (text.isEmpty() || text.length() > 50) {
                        throw new IllegalArgumentException("Название от 1 до 50 символов");
                    }
                    runTask(
                            () -> Http.read(api.createTag(Collections.singletonMap("name", text))),
                            tag -> {
                                if (!boxes.containsKey(tag.id)) {
                                    addTagCheckbox(tag, true);
                                } else {
                                    boxes.get(tag.id).setChecked(true);
                                }
                            });
                });
    }

    private RequestWrite readForm() {
        RequestWrite fields = new RequestWrite();
        fields.clientId = ((Client) clients.getSelectedItem()).id;
        fields.ceremonyTypeId = ((Ceremony) ceremonies.getSelectedItem()).id;
        fields.deceasedFullName = value(deceased);
        fields.ceremonyDate = value(date);
        String previousDate = original == null ? null : original.ceremonyDate;
        RequestValidation.validate(fields, previousDate);
        fields.price = Display.price(value(price));
        fields.comment = value(comment);
        fields.urgent = urgent.isChecked();
        if (original != null) {
            fields.status = statusCodes.get(statuses.getSelectedItemPosition());
            fields.version = original.version;
        }
        return fields;
    }

    private void saveRequest() {
        RequestWrite fields;
        try {
            fields = requestSaver.hasSavedRequest() ? null : readForm();
        } catch (IllegalArgumentException ex) {
            message(ex.getMessage());
            return;
        }
        Set<Long> wanted = new LinkedHashSet<>();
        for (Map.Entry<Long, CheckBox> entry : boxes.entrySet()) {
            if (entry.getValue().isChecked()) {
                wanted.add(entry.getKey());
            }
        }
        runTask(
                () -> requestSaver.save(uuid, fields, wanted),
                current -> {
                    original = current;
                    if (getIntent().getStringExtra("uuid") == null) {
                        requestScreen(RequestDetailActivity.class, current.uuid);
                    }
                    finish();
                },
                ex -> {
                    if (requestSaver.hasSavedRequest()) {
                        uuid = requestSaver.getSavedUuid();
                        for (android.view.View v :
                                Arrays.asList(
                                        clients,
                                        ceremonies,
                                        statuses,
                                        deceased,
                                        date,
                                        price,
                                        urgent,
                                        comment)) {
                            v.setEnabled(false);
                        }
                        message(
                                "Заявка "
                                        + requestSaver.getSavedRequestCode()
                                        + " сохранена. Повторите сохранение для сверки тегов. "
                                        + ex.getMessage());
                    } else if (ex instanceof Http.Failure f
                            && f.code == 409
                            && ex.getMessage().contains("изменена другим пользователем")) {
                        new AlertDialog.Builder(this)
                                .setMessage(ex.getMessage())
                                .setPositiveButton(
                                        "Загрузить актуальные данные", (d, w) -> loadRequest())
                                .setNegativeButton("Оставить форму", null)
                                .show();
                    } else {
                        message(ex.getMessage());
                    }
                });
    }
}
