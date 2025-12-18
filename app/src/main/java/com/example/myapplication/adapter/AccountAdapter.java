package com.example.myapplication.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.utils.MoneyUtils;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AccountAdapter extends RecyclerView.Adapter<AccountAdapter.AccountViewHolder> {

    private List<Account> accountList;
    private OnAccountActionListener listener;

    // [CODE CŨ GIỮ NGUYÊN] Biến ẩn/hiện số dư
    private boolean isShowBalance = false;

    public interface OnAccountActionListener {
        void onPayInstallment(Account account);
        void onSettle(Account account);
    }

    // [CODE CŨ GIỮ NGUYÊN] Constructor 1 tham số (Để MainActivity không bị lỗi)
    public AccountAdapter(List<Account> accountList) {
        this.accountList = accountList;
        this.listener = null;
    }

    // [CODE MỚI] Constructor 2 tham số (Để Loan/Savings Activity dùng)
    public AccountAdapter(List<Account> accountList, OnAccountActionListener listener) {
        this.accountList = accountList;
        this.listener = listener;
    }

    // [CODE CŨ GIỮ NGUYÊN] Hàm bật tắt mắt thần
    public void setShowBalance(boolean isShowBalance) {
        this.isShowBalance = isShowBalance;
        notifyDataSetChanged();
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

        holder.tvAccountNumber.setText("TK: " + account.getAccountNumber());

        // [CODE CŨ GIỮ NGUYÊN] Logic hiển thị số dư dựa trên isShowBalance
        if ("checking".equals(account.getType())) {
            if (isShowBalance) {
                holder.tvBalance.setText(MoneyUtils.formatVND(account.getBalance()));
            } else {
                holder.tvBalance.setText("******");
            }
        } else {
            // Vay và Tiết kiệm luôn hiện số tiền
            holder.tvBalance.setText(MoneyUtils.formatVND(account.getBalance()));
        }

        // [LOGIC BẢO VỆ] Nếu ở MainActivity (listener null) -> Ẩn nút
        if (listener == null) {
            holder.layoutButtons.setVisibility(View.GONE);
            holder.tvStatusMessage.setVisibility(View.GONE);
        } else if ("closed".equals(account.getStatus())) {
            holder.layoutButtons.setVisibility(View.GONE);
            holder.tvStatusMessage.setVisibility(View.VISIBLE);
        } else {
            holder.layoutButtons.setVisibility(View.VISIBLE);
            holder.tvStatusMessage.setVisibility(View.GONE);
        }

        String type = account.getType() != null ? account.getType() : "unknown";

        // --- XỬ LÝ THEO LOẠI ---
        if ("mortgage".equals(type)) {
            holder.tvAccountType.setText("KHOẢN VAY");
            holder.tvAccountType.setTextColor(0xFFD32F2F); // Đỏ
            holder.tvExtraInfo.setVisibility(View.VISIBLE);

            // [NÂNG CẤP] Tính ngày hạn trả
            Calendar cal = Calendar.getInstance();
            Date baseDate = (account.getLastInterestDate() != null) ?
                    account.getLastInterestDate().toDate() :
                    (account.getCreatedDate() != null ? account.getCreatedDate().toDate() : new Date());
            cal.setTime(baseDate);

            if ("bi_weekly_payment".equals(account.getInterestPaymentType())) {
                cal.add(Calendar.WEEK_OF_YEAR, 2);
            } else {
                cal.add(Calendar.MONTH, 1);
            }
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

            String frequency = "bi_weekly_payment".equals(account.getInterestPaymentType()) ? "/2 tuần" : "/tháng";
            String info = "Cần trả: " + MoneyUtils.formatVND(account.getMonthlyPayment()) + frequency +
                    "\n📅 Hạn trả: " + sdf.format(cal.getTime()) +
                    "\nLãi suất: " + (account.getAppliedInterestRate() * 100) + "%/năm";
            holder.tvExtraInfo.setText(info);

            if (listener != null) {
                holder.btnPayInstallment.setVisibility(View.VISIBLE);
                holder.btnSettle.setVisibility(View.VISIBLE);
                holder.btnSettle.setText("TẤT TOÁN HẾT");

                holder.btnPayInstallment.setOnClickListener(v -> listener.onPayInstallment(account));
                holder.btnSettle.setOnClickListener(v -> listener.onSettle(account));
            }

        } else if ("saving".equals(type)) {
            holder.tvAccountType.setText("SỔ TIẾT KIỆM");
            holder.tvAccountType.setTextColor(0xFF388E3C); // Xanh lá
            holder.tvExtraInfo.setVisibility(View.VISIBLE);
            holder.tvExtraInfo.setText("Lãi suất: " + (account.getAppliedInterestRate() * 100) + "%/năm" +
                    "\nKỳ hạn: " + account.getTerm() + " tháng");

            if (listener != null) {
                holder.btnPayInstallment.setVisibility(View.GONE);
                holder.btnSettle.setVisibility(View.VISIBLE);
                holder.btnSettle.setText("RÚT TIỀN / TẤT TOÁN");
                holder.btnSettle.setOnClickListener(v -> listener.onSettle(account));
            }

        } else {
            holder.tvAccountType.setText("TÀI KHOẢN CHÍNH");
            holder.tvAccountType.setTextColor(0xFF1976D2);
            holder.tvExtraInfo.setVisibility(View.GONE);
            holder.layoutButtons.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() { return accountList.size(); }

    public static class AccountViewHolder extends RecyclerView.ViewHolder {
        TextView tvAccountType, tvBalance, tvAccountNumber, tvExtraInfo, tvStatusMessage;
        Button btnPayInstallment, btnSettle;
        LinearLayout layoutButtons;

        public AccountViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAccountType = itemView.findViewById(R.id.tvAccountType);
            tvBalance = itemView.findViewById(R.id.tvBalance);
            tvAccountNumber = itemView.findViewById(R.id.tvAccountNumber);
            tvExtraInfo = itemView.findViewById(R.id.tvExtraInfo);
            tvStatusMessage = itemView.findViewById(R.id.tvStatusMessage);
            layoutButtons = itemView.findViewById(R.id.layoutButtons);
            btnPayInstallment = itemView.findViewById(R.id.btnPayInstallment);
            btnSettle = itemView.findViewById(R.id.btnSettle);
        }
    }
}