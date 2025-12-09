package com.example.myapplication.adapter;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.model.Transaction;
import com.example.myapplication.utils.MoneyUtils;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder> {

    private List<Transaction> transactionList;
    private String myUid;

    public TransactionAdapter(List<Transaction> transactionList, String myUid) {
        this.transactionList = transactionList;
        this.myUid = myUid;
    }

    @NonNull
    @Override
    public TransactionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_transaction, parent, false);
        return new TransactionViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TransactionViewHolder holder, int position) {
        Transaction trans = transactionList.get(position);

        // Date
        if (trans.getTimestamp() != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
            holder.tvDate.setText(sdf.format(trans.getTimestamp().toDate()));
        }

        // Logic hiển thị
        if (myUid.equals(trans.getSenderId())) {
            // TIỀN ĐI
            String destName = trans.getReceiverName();

            // Nếu có tên ngân hàng khác -> Hiển thị tên ngân hàng
            if (trans.getBankName() != null && !trans.getBankName().equals("NOVA BANK")) {
                destName = trans.getReceiverAccount() + " (" + trans.getBankName() + ")";
            }

            holder.tvContent.setText("Chuyển đến: " + destName + "\nND: " + trans.getContent());
            holder.tvAmount.setText("-" + MoneyUtils.formatVND(trans.getAmount()));
            holder.tvAmount.setTextColor(Color.RED);

        } else if (myUid.equals(trans.getReceiverId())) {
            // TIỀN ĐẾN
            holder.tvContent.setText("Nhận từ: " + trans.getSourceAccount() + "\nND: " + trans.getContent());
            holder.tvAmount.setText("+" + MoneyUtils.formatVND(trans.getAmount()));
            holder.tvAmount.setTextColor(Color.parseColor("#4CAF50"));
        }
    }

    @Override
    public int getItemCount() {
        return transactionList.size();
    }

    static class TransactionViewHolder extends RecyclerView.ViewHolder {
        TextView tvContent, tvDate, tvAmount;
        public TransactionViewHolder(@NonNull View itemView) {
            super(itemView);
            tvContent = itemView.findViewById(R.id.tvContent);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvAmount = itemView.findViewById(R.id.tvAmount);
        }
    }
}