package ru.funeralagency.android.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import okhttp3.ResponseBody;

import ru.funeralagency.android.R;
import ru.funeralagency.android.model.Models.*;
import ru.funeralagency.android.net.Http;
import ru.funeralagency.android.ui.adapter.RequestAdapter;
import ru.funeralagency.android.util.*;
import ru.funeralagency.android.util.Display;

import java.io.*;
import java.util.*;

public final class RequestsActivity extends Screen {
    private final Map<String, String> filters = new LinkedHashMap<>();
    private final Set<String> selected = new LinkedHashSet<>();
    private int page, totalPages;
    private long revision;
    private EditText search;
    private TextView counter;
    private Button previous, next;
    private RecyclerView list;
    private SwipeRefreshLayout swipe;
    private Lookups lookups;
    private Map<String, String> exportFilters;
    private final ActivityResultLauncher<String> destination =
            registerForActivityResult(
                    new ActivityResultContracts.CreateDocument("text/csv"), this::export);
    private final ActivityResultLauncher<Intent> requestEditor =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        lookups = null;
                        selected.clear();
                        if (user() != null) {
                            refresh();
                        }
                    });

    @Override
    protected void showScreen(Bundle state) {
        filters.put("archived", "false");
        filters.put("sort", "createdAt,desc");
        if (state != null) {
            Bundle saved = state.getBundle("filters");
            if (saved != null)
                for (String key : saved.keySet()) filters.put(key, saved.getString(key));
            page = state.getInt("page");
        }
        search = field(content, "Поиск по заявкам", filters.get("q"));
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener(
                (v, id, event) -> {
                    applySearch();
                    return true;
                });
        LinearLayout actions = new LinearLayout(this);
        content.addView(actions);
        button(actions, "Найти", this::applySearch);
        previous =
                button(
                        actions,
                        "Назад",
                        () -> {
                            page--;
                            refresh();
                        });
        next =
                button(
                        actions,
                        "Далее",
                        () -> {
                            page++;
                            refresh();
                        });
        counter = label(content, "");
        swipe = new SwipeRefreshLayout(this);
        list = new RecyclerView(this);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.addItemDecoration(new DividerItemDecoration(this, DividerItemDecoration.VERTICAL));
        swipe.addView(list);
        LinearLayout root = (LinearLayout) findViewById(R.id.scroll).getParent();
        root.addView(swipe, new LinearLayout.LayoutParams(-1, 0, 1));
        swipe.setOnRefreshListener(
                () -> {
                    if (!busy) refresh();
                    else swipe.setRefreshing(false);
                });
        refresh();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        Bundle saved = new Bundle();
        for (Map.Entry<String, String> entry : filters.entrySet())
            saved.putString(entry.getKey(), entry.getValue());
        state.putBundle("filters", saved);
        state.putInt("page", page);
    }

    private void openRequestScreen(Class<?> screen, String uuid) {
        Intent intent = new Intent(this, screen);
        if (uuid != null) {
            intent.putExtra("uuid", uuid);
        }
        requestEditor.launch(intent);
    }

    private void applySearch() {
        put(filters, "q", value(search));
        changed();
    }

    private static void put(Map<String, String> map, String key, String value) {
        if (value.isEmpty()) map.remove(key);
        else map.put(key, value);
    }

    private void changed() {
        revision++;
        page = 0;
        selected.clear();
        if (!busy) refresh();
    }

    private void refresh() {
        setTitle("true".equals(filters.get("archived")) ? "Архив заявок" : "Заявки");
        Map<String, String> query = new HashMap<>(filters);
        query.put("page", Integer.toString(page));
        query.put("size", "20");
        long sent = revision;
        runTask(
                () -> {
                    if (lookups == null) lookups = new Lookups(api);
                    return Http.read(api.requests(query));
                },
                data -> {
                    swipe.setRefreshing(false);
                    if (sent != revision) {
                        refresh();
                        return;
                    }
                    totalPages = data.totalPages;
                    if (page > 0 && page >= totalPages) {
                        page = Math.max(0, totalPages - 1);
                        refresh();
                        return;
                    }
                    list.setAdapter(
                            new RequestAdapter(
                                    data.content,
                                    lookups,
                                    user().canEditRequests() ? selected : null,
                                    row -> {
                                        if (!busy)
                                            openRequestScreen(
                                                    RequestDetailActivity.class, row.uuid);
                                    },
                                    this::counter));
                    previous.setEnabled(page > 0);
                    next.setEnabled(page + 1 < totalPages);
                    counter();
                    if (data.content.isEmpty()) message("Заявки не найдены");
                },
                ex -> {
                    swipe.setRefreshing(false);
                    if (sent != revision) refresh();
                    else retry(ex, this::refresh);
                });
    }

    private void counter() {
        counter.setText(
                getString(
                        R.string.page_counter,
                        totalPages == 0 ? 0 : page + 1,
                        totalPages,
                        selected.isEmpty() ? "" : " · Выбрано: " + selected.size()));
        invalidateOptionsMenu();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.requests, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        boolean write = user() != null && user().canEditRequests();
        for (int i = 0; i < menu.size(); i++) menu.getItem(i).setEnabled(!busy && lookups != null);
        menu.findItem(R.id.create).setVisible(write);
        menu.findItem(R.id.csv_import).setVisible(write);
        menu.findItem(R.id.bulk).setVisible(write && !selected.isEmpty());
        menu.findItem(R.id.archive)
                .setTitle(
                        "true".equals(filters.get("archived"))
                                ? "Активные заявки"
                                : "Показать архив");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (busy) return true;
        if (id == R.id.filters) filtersDialog();
        else if (id == R.id.archive) {
            filters.put("archived", String.valueOf(!Boolean.parseBoolean(filters.get("archived"))));
            changed();
        } else if (id == R.id.csv_export) {
            exportFilters = new HashMap<>(filters);
            destination.launch("заявки.csv");
        } else if (id == R.id.create && user().canEditRequests())
            openRequestScreen(RequestFormActivity.class, null);
        else if (id == R.id.csv_import && user().canEditRequests())
            openRequestScreen(ImportActivity.class, null);
        else if (id == R.id.bulk && user().canEditRequests()) bulkDialog();
        else return super.onOptionsItemSelected(item);
        return true;
    }

    private void filtersDialog() {
        LinearLayout panel = panel();
        Map<String, String> draft = new LinkedHashMap<>(filters);
        List<Runnable> apply = new ArrayList<>();
        Map<String, String> clients = new LinkedHashMap<>(),
                types = new LinkedHashMap<>(),
                tags = new LinkedHashMap<>();
        for (Client c : lookups.clients) clients.put("" + c.id, c.fullName);
        for (Ceremony t : lookups.types) types.put("" + t.id, t.name);
        for (Tag t : lookups.tags) tags.put("" + t.id, t.name);
        filterChoice(panel, "Клиент", "client", clients, draft, apply);
        filterChoice(panel, "Тип церемонии", "ceremonyTypeId", types, draft, apply);
        filterChoice(panel, "Тег", "tag", tags, draft, apply);
        Map<String, String> statuses = new LinkedHashMap<>();
        for (String s : Display.STATUSES) statuses.put(s, Display.status(s));
        filterChoice(panel, "Статус", "status", statuses, draft, apply);
        Map<String, String> urgent = new LinkedHashMap<>();
        urgent.put("true", "Да");
        urgent.put("false", "Нет");
        filterChoice(panel, "Срочность", "urgent", urgent, draft, apply);
        EditText priority = field(panel, "Приоритет (целое число от 0)", draft.get("priority"));
        EditText min = field(panel, "Цена от", draft.get("minPrice"));
        EditText max = field(panel, "Цена до", draft.get("maxPrice"));
        List<String> sorts =
                Arrays.asList(
                        "createdAt,desc",
                        "createdAt,asc",
                        "ceremonyDate,asc",
                        "ceremonyDate,desc",
                        "price,asc",
                        "price,desc");
        Spinner sort =
                select(
                        panel,
                        "Сортировка",
                        Arrays.asList(
                                "Сначала новые",
                                "Сначала старые",
                                "Дата по возрастанию",
                                "Дата по убыванию",
                                "Сначала дешевле",
                                "Сначала дороже"),
                        sorts.indexOf(draft.get("sort")));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel);
        AlertDialog dialog =
                new AlertDialog.Builder(this)
                        .setTitle("Фильтры")
                        .setView(scroll)
                        .setPositiveButton("Применить", null)
                        .setNegativeButton("Отмена", null)
                        .setNeutralButton(
                                "Сбросить",
                                (d, w) -> {
                                    String archived = filters.get("archived");
                                    filters.clear();
                                    filters.put("archived", archived);
                                    filters.put("sort", "createdAt,desc");
                                    search.setText("");
                                    changed();
                                })
                        .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                        v -> {
                            try {
                                if (!value(priority).isEmpty()
                                        && (!value(priority).matches("[0-9]{1,10}")
                                                || Long.parseLong(value(priority))
                                                        > Integer.MAX_VALUE))
                                    throw new IllegalArgumentException(
                                            "Укажите неотрицательный целый приоритет");
                                put(draft, "priority", value(priority));
                                put(
                                        draft,
                                        "minPrice",
                                        value(min).isEmpty()
                                                ? ""
                                                : Display.price(value(min)).toPlainString());
                                put(
                                        draft,
                                        "maxPrice",
                                        value(max).isEmpty()
                                                ? ""
                                                : Display.price(value(max)).toPlainString());
                                for (Runnable choice : apply) choice.run();
                                draft.put("sort", sorts.get(sort.getSelectedItemPosition()));
                                filters.clear();
                                filters.putAll(draft);
                                dialog.dismiss();
                                changed();
                            } catch (IllegalArgumentException ex) {
                                Toast.makeText(this, ex.getMessage(), Toast.LENGTH_LONG).show();
                            }
                        });
    }

    private void filterChoice(
            LinearLayout panel,
            String title,
            String key,
            Map<String, String> options,
            Map<String, String> draft,
            List<Runnable> apply) {
        List<String> keys = new ArrayList<>(options.keySet()),
                names = new ArrayList<>(options.values());
        keys.add(0, "");
        names.add(0, "Все");
        Spinner spinner = select(panel, title, names, keys.indexOf(draft.get(key)));
        apply.add(() -> put(draft, key, keys.get(spinner.getSelectedItemPosition())));
    }

    private void bulkDialog() {
        String[] names = {
            "Архивировать", "Восстановить", "Изменить статус", "Добавить тег", "Удалить тег"
        };
        String[] operations = {"ARCHIVE", "RESTORE", "CHANGE_STATUS", "ADD_TAG", "REMOVE_TAG"};
        new AlertDialog.Builder(this)
                .setTitle("Выбрано заявок: " + selected.size())
                .setItems(
                        names,
                        (dialog, index) -> chooseBulkOperation(operations[index], names[index]))
                .show();
    }

    private void chooseBulkOperation(String operation, String title) {
        Map<String, Object> command = new LinkedHashMap<>();
        command.put("uuids", new ArrayList<>(selected));
        command.put("operation", operation);
        if (operation.equals("ARCHIVE") || operation.equals("RESTORE")) {
            confirm(title + " выбранные заявки?", () -> sendBulk(command));
            return;
        }

        boolean changeStatus = operation.equals("CHANGE_STATUS");
        List<String> choices = new ArrayList<>();
        if (changeStatus) {
            for (String status : Display.STATUSES) {
                choices.add(Display.status(status));
            }
        } else {
            for (Tag tag : lookups.tags) {
                choices.add(tag.name);
            }
        }
        if (choices.isEmpty()) {
            message("Сначала создайте тег в форме заявки");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(
                        choices.toArray(new String[0]),
                        (dialog, index) -> {
                            if (changeStatus) {
                                command.put("status", Display.STATUSES[index]);
                            } else {
                                command.put("tagId", lookups.tags.get(index).id);
                            }
                            sendBulk(command);
                        })
                .show();
    }

    private void sendBulk(Map<String, Object> command) {
        runTask(
                () -> Http.read(api.bulk(command)),
                result -> {
                    selected.clear();
                    StringBuilder text =
                            new StringBuilder(
                                    "Успешно: "
                                            + result.successful.size()
                                            + " · Ошибок: "
                                            + result.errors.size());
                    for (RowError err : result.errors)
                        text.append("\n").append(err.uuid).append(": ").append(err.message);
                    new AlertDialog.Builder(this)
                            .setMessage(text)
                            .setPositiveButton("Закрыть", null)
                            .show();
                    refresh();
                });
    }

    private void export(Uri uri) {
        if (uri == null) return;
        Map<String, String> query = new HashMap<>(exportFilters == null ? filters : exportFilters);
        runTask(
                () -> {
                    try (ResponseBody body = Http.read(api.export(query));
                            InputStream input = body.byteStream();
                            OutputStream output =
                                    getContentResolver().openOutputStream(uri, "wt")) {
                        if (output == null)
                            throw new IOException("Не удалось открыть документ для записи");
                        byte[] bytes = new byte[8192];
                        int count;
                        while ((count = input.read(bytes)) != -1) output.write(bytes, 0, count);
                    }
                    return true;
                },
                ok -> message("CSV сохранён"));
    }
}
