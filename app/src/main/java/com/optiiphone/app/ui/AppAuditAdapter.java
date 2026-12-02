package com.optiiphone.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.optiiphone.app.R;
import com.optiiphone.app.core.BackgroundAppManager;
import com.optiiphone.app.core.SamsungDeviceInspector;

import java.util.ArrayList;
import java.util.List;

public final class AppAuditAdapter extends RecyclerView.Adapter<AppAuditAdapter.ViewHolder> {

    public interface OnAppActionListener {
        void onAppAction(@NonNull BackgroundAppManager.AppStorageEntry entry);
    }

    private final List<BackgroundAppManager.AppStorageEntry> items = new ArrayList<>();
    private final OnAppActionListener listener;
    private boolean hasUsagePermission = false;

    public AppAuditAdapter(@NonNull OnAppActionListener listener) {
        this.listener = listener;
    }

    public void submit(@NonNull List<BackgroundAppManager.AppStorageEntry> data, boolean hasUsage) {
        this.hasUsagePermission = hasUsage;
        items.clear();
        items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_app_audit_row, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        BackgroundAppManager.AppStorageEntry app = items.get(position);
        String title = app.isBloatCandidate ? app.label + " · Redundante/Pré-instalado" : app.label;
        holder.tvName.setText(title);
        if (hasUsagePermission && app.totalBytes > 0) {
            holder.tvDetail.setText("Cache: " + SamsungDeviceInspector.formatBytes(app.cacheBytes)
                    + " · Total: " + SamsungDeviceInspector.formatBytes(app.totalBytes));
        } else {
            holder.tvDetail.setText(app.packageName);
        }
        holder.btnAction.setOnClickListener(v -> listener.onAppAction(app));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvName;
        final TextView tvDetail;
        final MaterialButton btnAction;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvAppName);
            tvDetail = itemView.findViewById(R.id.tvAppDetail);
            btnAction = itemView.findViewById(R.id.btnAppCleanCache);
        }
    }
}
