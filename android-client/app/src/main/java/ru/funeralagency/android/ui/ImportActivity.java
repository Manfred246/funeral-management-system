package ru.funeralagency.android.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.*;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import ru.funeralagency.android.model.Models.*;
import ru.funeralagency.android.net.Http;
import ru.funeralagency.android.util.CsvFile;

import java.util.Arrays;

public final class ImportActivity extends Screen {
    private static final String[] MODES = {"CREATE_ONLY", "UPSERT_BY_REQUEST_CODE"};
    private CsvFile file;
    private Spinner mode;
    private Button apply;
    private TextView report;
    private String verifiedMode;
    private final ActivityResultLauncher<String[]> picker =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(),
                    uri -> {
                        if (uri == null) return;
                        resetPreview();
                        file = null;
                        runTask(
                                () -> CsvFile.read(getContentResolver(), uri),
                                value -> {
                                    file = value;
                                    report.setText(ru.funeralagency.android.R.string.csv_selected);
                                });
                    });

    @Override
    protected boolean hasRequiredRole(User user) {
        return user.canEditRequests();
    }

    @Override
    protected void showScreen(Bundle state) {
        setTitle("Импорт CSV");
        mode =
                select(
                        content,
                        "Режим импорта",
                        Arrays.asList("Только создание", "Создание и обновление по коду заявки"),
                        0);
        button(
                content,
                "Выбрать файл",
                () ->
                        picker.launch(
                                new String[] {
                                    "text/*",
                                    "application/csv",
                                    "application/octet-stream",
                                    "application/vnd.ms-excel"
                                }));
        button(content, "Проверить CSV", this::preview);
        apply =
                button(
                        content,
                        "Применить импорт",
                        () -> confirm("Импортировать проверенные строки?", this::apply));
        report = label(content, "Выберите CSV в кодировке UTF-8");
        apply.setEnabled(false);
        mode.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    public void onItemSelected(
                            AdapterView<?> parent, View view, int position, long id) {
                        resetPreview();
                    }

                    public void onNothingSelected(AdapterView<?> parent) {
                        resetPreview();
                    }
                });
    }

    private String selectedMode() {
        return MODES[mode.getSelectedItemPosition()];
    }

    private void resetPreview() {
        verifiedMode = null;
        apply.setEnabled(false);
        report.setText(
                file == null ? "Выберите CSV в кодировке UTF-8" : "Проверьте выбранный файл");
    }

    private void preview() {
        if (file == null) {
            message("Сначала выберите файл");
            return;
        }
        resetPreview();
        String sent = selectedMode();
        mode.setEnabled(false);
        runTask(
                () -> Http.read(api.preview(file.part(), CsvFile.mode(sent))),
                result -> {
                    mode.setEnabled(true);
                    StringBuilder text =
                            new StringBuilder(
                                    "Корректных строк: "
                                            + result.validCount
                                            + " · Ошибок: "
                                            + result.errorCount);
                    for (RowError row : result.errors)
                        text.append("\nСтрока ").append(row.line).append(": ").append(row.message);
                    report.setText(text);
                    if (result.canApply()) {
                        verifiedMode = sent;
                        apply.setEnabled(true);
                    }
                },
                ex -> {
                    mode.setEnabled(true);
                    message(ex.getMessage());
                });
    }

    private void apply() {
        String sent = verifiedMode;
        if (sent == null || !sent.equals(selectedMode())) return;
        resetPreview();
        mode.setEnabled(false);
        runTask(
                () -> Http.read(api.apply(file.part(), CsvFile.mode(sent))),
                result -> {
                    mode.setEnabled(true);
                    StringBuilder text =
                            new StringBuilder(
                                    "Импортировано: "
                                            + result.successful.size()
                                            + " · Ошибок: "
                                            + result.errors.size());
                    for (Imported row : result.successful)
                        text.append("\nСтрока ")
                                .append(row.line)
                                .append(": ")
                                .append(row.requestCode);
                    for (RowError row : result.errors)
                        text.append("\nСтрока ").append(row.line).append(": ").append(row.message);
                    report.setText(text);
                },
                ex -> {
                    mode.setEnabled(true);
                    report.setText(
                            getString(
                                    ru.funeralagency.android.R.string.csv_uncertain,
                                    ex.getMessage()));
                });
    }
}
