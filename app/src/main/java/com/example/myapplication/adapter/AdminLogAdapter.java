package com.example.myapplication.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.myapplication.R;
import com.example.myapplication.model.AdminLog;
import java.util.List;

public class AdminLogAdapter extends RecyclerView.Adapter<AdminLogAdapter.LogViewHolder> {

    private List<AdminLog> logList;

    public AdminLogAdapter(List<AdminLog> logList) {
        this.logList = logList;
    }

    @NonNull
    @Override
    public LogViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_admin_log, parent, false);
        return new LogViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull LogViewHolder holder, int position) {
        AdminLog log = logList.get(position);

        holder.tvAction.setText(log.getAction());
        holder.tvTime.setText(log.getFormattedDate());
        holder.tvOfficer.setText("Nhân viên ID: " + log.getOfficerId());
        holder.tvReason.setText("Lý do: " + log.getReason());
        holder.tvDetails.setText(log.getDetails());
    }

    @Override
    public int getItemCount() {
        return logList.size();
    }

    public static class LogViewHolder extends RecyclerView.ViewHolder {
        TextView tvAction, tvTime, tvOfficer, tvReason, tvDetails;

        public LogViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAction = itemView.findViewById(R.id.tvLogAction);
            tvTime = itemView.findViewById(R.id.tvLogTime);
            tvOfficer = itemView.findViewById(R.id.tvLogOfficer);
            tvReason = itemView.findViewById(R.id.tvLogReason);
            tvDetails = itemView.findViewById(R.id.tvLogDetails);
        }
    }
}