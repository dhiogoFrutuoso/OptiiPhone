package com.optiiphone.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.optiiphone.app.R;
import com.optiiphone.app.core.OptimizationHistoryStore;
import com.optiiphone.app.core.SamsungDeviceInspector;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {

    private final List<OptimizationHistoryStore.SessionEntry> items = new ArrayList<>();
    private final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());

    public void submit(@NonNull List<OptimizationHistoryStore.SessionEntry> data) {
        items.clear();
        items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history_row, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        OptimizationHistoryStore.SessionEntry e = items.get(position);
        holder.tvTitle.setText(sdf.format(new Date(e.timestampMs)) + " · " + e.actionTitle);
        holder.tvSub.setText(String.format(Locale.getDefault(),
                "Espaço: %s · RAM: +%s · %s",
                SamsungDeviceInspector.formatBytes(e.bytesFreed),
                SamsungDeviceInspector.formatBytes(e.ramFreedBytes),
                e.bankingSafeAfter ? "Modo Banco OK" : "Modo Dev Ativo"));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvTitle;
        final TextView tvSub;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvHistoryTitle);
            tvSub = itemView.findViewById(R.id.tvHistorySub);
        }
    }
}
