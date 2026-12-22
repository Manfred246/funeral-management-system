package ru.funeralagency.android.ui.adapter;

import android.view.*;
import android.widget.*;

import androidx.recyclerview.widget.RecyclerView;

import ru.funeralagency.android.model.Models.Request;
import ru.funeralagency.android.util.*;
import ru.funeralagency.android.util.Display;

import java.util.*;
import java.util.function.Consumer;

public final class RequestAdapter extends RecyclerView.Adapter<RequestAdapter.Row> {
    private final List<Request> rows;
    private final Lookups lookups;
    private final Set<String> selected;
    private final Consumer<Request> open;
    private final Runnable selectionChanged;

    public RequestAdapter(
            List<Request> rows,
            Lookups lookups,
            Set<String> selected,
            Consumer<Request> open,
            Runnable selectionChanged) {
        this.rows = rows;
        this.lookups = lookups;
        this.selected = selected;
        this.open = open;
        this.selectionChanged = selectionChanged;
    }

    static class Row extends RecyclerView.ViewHolder {
        final CheckBox check;
        final TextView title;

        Row(LinearLayout layout, CheckBox check, TextView title) {
            super(layout);
            this.check = check;
            this.title = title;
        }
    }

    @Override
    public Row onCreateViewHolder(ViewGroup parent, int type) {
        LinearLayout layout = new LinearLayout(parent.getContext());
        layout.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
        layout.setGravity(Gravity.CENTER_VERTICAL);
        int gap = Math.round(12 * parent.getResources().getDisplayMetrics().density);
        layout.setPadding(gap, gap, gap, gap);
        CheckBox check = new CheckBox(parent.getContext());
        TextView title = new TextView(parent.getContext());
        title.setTextSize(16);
        layout.addView(check);
        layout.addView(title);
        return new Row(layout, check, title);
    }

    @Override
    public void onBindViewHolder(Row row, int position) {
        Request request = rows.get(position);
        row.title.setText(
                row.title
                        .getContext()
                        .getString(
                                ru.funeralagency.android.R.string.request_row,
                                request.requestCode,
                                Display.status(request.status),
                                request.deceasedFullName,
                                lookups.client(request.clientId),
                                Display.date(request.ceremonyDate),
                                Display.money(request.price)));
        row.itemView.setOnClickListener(v -> open.accept(request));
        row.check.setOnCheckedChangeListener(null);
        row.check.setVisibility(selected == null ? View.GONE : View.VISIBLE);
        if (selected == null) return;
        row.check.setContentDescription("Выбрать " + request.requestCode);
        row.check.setChecked(selected.contains(request.uuid));
        row.check.setOnCheckedChangeListener(
                (b, on) -> {
                    if (on) selected.add(request.uuid);
                    else selected.remove(request.uuid);
                    selectionChanged.run();
                });
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }
}
