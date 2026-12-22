package ru.funeralagency.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import retrofit2.Call;

import ru.funeralagency.android.AgencyApp;
import ru.funeralagency.android.R;
import ru.funeralagency.android.model.Models.User;
import ru.funeralagency.android.net.*;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public abstract class Screen extends AppCompatActivity {
    protected AgencyNetwork net;
    protected FuneralAgencyApi api;
    protected LinearLayout content;
    private TextView feedback;
    private View progress;
    protected boolean busy;
    private boolean opened;
    private final java.util.Map<View, Boolean> enabledBefore = new java.util.IdentityHashMap<>();

    protected abstract void showScreen(Bundle state);

    protected boolean hasRequiredRole(User user) {
        return true;
    }

    protected boolean requiresAuthentication() {
        return true;
    }

    protected boolean allowsTemporaryPassword() {
        return false;
    }

    @Override
    protected final void onCreate(Bundle state) {
        super.onCreate(state);
        net = ((AgencyApp) getApplication()).network;
        api = net.api;
        setContentView(R.layout.screen);
        content = findViewById(R.id.content);
        feedback = findViewById(R.id.feedback);
        progress = findViewById(R.id.progress);
        if (guard()) {
            opened = true;
            showScreen(state);
        }
    }

    protected User user() {
        return net.session.user();
    }

    private boolean guard() {
        if (!requiresAuthentication()) return true;
        User current = user();
        if (current == null) {
            root(LoginActivity.class);
            return false;
        }
        if (current.isPasswordChangeRequired() && !allowsTemporaryPassword()) {
            root(PasswordActivity.class);
            return false;
        }
        if (!hasRequiredRole(current)) {
            root(MenuActivity.class);
            return false;
        }
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (opened && !isFinishing()) guard();
    }

    protected void go(Class<?> screen) {
        startActivity(new Intent(this, screen));
    }

    protected void requestScreen(Class<?> screen, String uuid) {
        startActivity(new Intent(this, screen).putExtra("uuid", uuid));
    }

    protected void root(Class<?> screen) {
        startActivity(
                new Intent(this, screen)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    protected void home() {
        if (user() == null) root(LoginActivity.class);
        else root(user().isPasswordChangeRequired() ? PasswordActivity.class : MenuActivity.class);
    }

    protected boolean alive() {
        return !isDestroyed() && !isFinishing();
    }

    protected <T> void runTask(Callable<T> work, Consumer<T> done) {
        runTask(work, done, e -> message(e.getMessage()));
    }

    protected <T> void runTask(Callable<T> work, Consumer<T> done, Consumer<Exception> failed) {
        if (busy) return;
        busy = true;
        disableInputs((ViewGroup) findViewById(android.R.id.content));
        progress.setVisibility(View.VISIBLE);
        message("");
        invalidateOptionsMenu();
        ((AgencyApp) getApplication())
                .io.execute(
                        () -> {
                            try {
                                T value = work.call();
                                runOnUiThread(
                                        () -> {
                                            if (complete()) done.accept(value);
                                        });
                            } catch (Exception ex) {
                                runOnUiThread(
                                        () -> {
                                            if (complete()) failed.accept(ex);
                                        });
                            }
                        });
    }

    private void disableInputs(ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View view = group.getChildAt(i);
            if (view instanceof Button || view instanceof EditText || view instanceof Spinner) {
                enabledBefore.put(view, view.isEnabled());
                view.setEnabled(false);
            }
            if (view instanceof ViewGroup children) disableInputs(children);
        }
    }

    private boolean complete() {
        if (!alive()) return false;
        busy = false;
        for (java.util.Map.Entry<View, Boolean> entry : enabledBefore.entrySet())
            entry.getKey().setEnabled(entry.getValue());
        enabledBefore.clear();
        progress.setVisibility(View.INVISIBLE);
        invalidateOptionsMenu();
        return guard();
    }

    protected <T> void load(Call<T> call, Consumer<T> done, Runnable retry) {
        runTask(() -> Http.read(call), done, ex -> retry(ex, retry));
    }

    protected void retry(Exception ex, Runnable action) {
        message(ex.getMessage());
        new AlertDialog.Builder(this)
                .setTitle("Не удалось загрузить данные")
                .setMessage(ex.getMessage())
                .setPositiveButton("Повторить", (d, w) -> action.run())
                .setNegativeButton("Закрыть", null)
                .show();
    }

    protected void message(String text) {
        feedback.setText(text);
        feedback.setVisibility(text == null || text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    protected void confirm(String question, Runnable accepted) {
        new AlertDialog.Builder(this)
                .setMessage(question)
                .setPositiveButton("Подтвердить", (d, w) -> accepted.run())
                .setNegativeButton("Отмена", null)
                .show();
    }

    protected void logout() {
        runTask(
                () -> {
                    net.logout();
                    return true;
                },
                ignored -> root(LoginActivity.class));
    }

    protected TextView label(LinearLayout parent, String text) {
        TextView view = new TextView(this);
        view.setTextSize(16);
        view.setPadding(0, dp(6), 0, dp(6));
        view.setText(text);
        parent.addView(view);
        return view;
    }

    protected void heading(LinearLayout parent, String text) {
        TextView view = label(parent, text);
        view.setTypeface(null, android.graphics.Typeface.BOLD);
        view.setTextSize(19);
    }

    protected Button button(LinearLayout parent, String title, Runnable action) {
        Button view = new Button(this);
        view.setAllCaps(false);
        view.setText(title);
        view.setOnClickListener(
                v -> {
                    if (!busy) action.run();
                });
        parent.addView(view);
        return view;
    }

    protected EditText field(LinearLayout parent, String hint, String value) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setHint(hint);
        edit.setText(value);
        parent.addView(edit);
        return edit;
    }

    protected EditText secret(LinearLayout parent, String hint) {
        EditText edit = field(parent, hint, "");
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        edit.setSaveEnabled(false);
        edit.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        return edit;
    }

    protected String value(EditText edit) {
        return edit.getText().toString().trim();
    }

    protected CheckBox check(LinearLayout parent, String text, boolean checked) {
        CheckBox box = new CheckBox(this);
        box.setText(text);
        box.setChecked(checked);
        parent.addView(box);
        return box;
    }

    protected <T> Spinner select(LinearLayout parent, String title, List<T> options, int selected) {
        label(parent, title);
        Spinner spinner = new Spinner(this);
        ArrayAdapter<T> adapter =
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, options);
        spinner.setAdapter(adapter);
        spinner.setSelection(Math.max(0, selected));
        spinner.setContentDescription(title);
        parent.addView(spinner);
        return spinner;
    }

    protected LinearLayout panel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), 0, dp(16), 0);
        return panel;
    }

    protected void dialog(String title, LinearLayout panel, Runnable submit) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel);
        AlertDialog dialog =
                new AlertDialog.Builder(this)
                        .setTitle(title)
                        .setView(scroll)
                        .setPositiveButton("Сохранить", null)
                        .setNegativeButton("Отмена", null)
                        .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                        v -> {
                            try {
                                submit.run();
                                dialog.dismiss();
                            } catch (IllegalArgumentException ex) {
                                Toast.makeText(this, ex.getMessage(), Toast.LENGTH_LONG).show();
                            }
                        });
    }

    protected int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    protected void pages(int page, int total, Consumer<Integer> selectPage) {
        label(content, "Страница " + (total == 0 ? 0 : page + 1) + " из " + total);
        if (page > 0) button(content, "Предыдущая", () -> selectPage.accept(page - 1));
        if (page + 1 < total) button(content, "Следующая", () -> selectPage.accept(page + 1));
    }
}
