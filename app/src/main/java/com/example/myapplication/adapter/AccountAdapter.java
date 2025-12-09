package com.example.myapplication.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.utils.MoneyUtils;
import java.util.List;

public class AccountAdapter extends RecyclerView.Adapter<AccountAdapter.AccountViewHolder> {

    private List<Account> accountList;

    public AccountAdapter(List<Account> accountList) {
        this.accountList = accountList;
    }

    @NonNull
    @Override
    public AccountViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_account, parent, false);
        return new AccountViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AccountViewHolder holder, int position) {
        Account account = accountList.get(position);

        // 1. Hiển thị thông tin chung
        holder.tvAccountNumber.setText("STK: " + account.getAccountNumber());
        holder.tvBalance.setText(MoneyUtils.formatVND(account.getBalance()));

        String type = account.getType() != null ? account.getType() : "unknown";
        holder.tvAccountType.setText(type.toUpperCase() + " ACCOUNT");

        // 2. Xử lý hiển thị riêng cho từng loại
        if ("saving".equals(type)) {
            // Loại Tiết Kiệm: Hiện lãi suất
            holder.tvExtraInfo.setVisibility(View.VISIBLE);
            // Nhân 100 để ra phần trăm (0.055 -> 5.5%)
            double rate = account.getAppliedInterestRate() * 100;
            holder.tvExtraInfo.setText("Lãi suất: " + String.format("%.1f", rate) + "%/năm");

        } else if ("mortgage".equals(type)) {
            // Loại Vay: Hiện số tiền phải trả hàng tháng
            holder.tvExtraInfo.setVisibility(View.VISIBLE);
            holder.tvExtraInfo.setText("Trả hàng tháng: " + MoneyUtils.formatVND(account.getMonthlyPayment()));

        } else {
            // Loại Checking hoặc khác: Ẩn đi
            holder.tvExtraInfo.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return accountList.size();
    }

    public static class AccountViewHolder extends RecyclerView.ViewHolder {
        TextView tvAccountType, tvBalance, tvAccountNumber, tvExtraInfo; // Thêm tvExtraInfo

        public AccountViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAccountType = itemView.findViewById(R.id.tvAccountType);
            tvBalance = itemView.findViewById(R.id.tvBalance);
            tvAccountNumber = itemView.findViewById(R.id.tvAccountNumber);
            tvExtraInfo = itemView.findViewById(R.id.tvExtraInfo); // Ánh xạ
        }
    }
}