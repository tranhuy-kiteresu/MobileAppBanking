package com.example.myapplication.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.utils.MoneyUtils;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class AccountAdapter extends RecyclerView.Adapter<AccountAdapter.AccountViewHolder> {

    private List<Account> accountList;
    private OnItemClickListener listener;

    // Biến trạng thái hiển thị số dư
    private boolean isShowBalance = false;

    public AccountAdapter(List<Account> accountList) {
        this.accountList = accountList;
        this.listener = null;
    }

    public interface OnItemClickListener {
        void onSettleClick(Account account);
    }

    public AccountAdapter(List<Account> accountList, OnItemClickListener listener) {
        this.accountList = accountList;
        this.listener = listener;
    }

    public void setShowBalance(boolean isShow) {
        this.isShowBalance = isShow;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AccountViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // Sử dụng layout item_account.xml
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_account, parent, false);
        return new AccountViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AccountViewHolder holder, int position) {
        Account account = accountList.get(position);

        holder.tvAccountNumber.setText("TK: " + account.getAccountNumber());

        String type = account.getType() != null ? account.getType() : "unknown";

        // --- XỬ LÝ ẨN/HIỆN SỐ DƯ ---
        if ("checking".equals(type)) {
            holder.tvAccountType.setText("TÀI KHOẢN CHÍNH");
            holder.tvAccountType.setTextColor(0xFF1976D2); // Xanh dương

            if (isShowBalance) {
                holder.tvBalance.setText(MoneyUtils.formatVND(account.getBalance()));
            } else {
                holder.tvBalance.setText("******");
            }
        } else {
            // Saving/Mortgage luôn hiện tiền
            holder.tvBalance.setText(MoneyUtils.formatVND(account.getBalance()));
        }

        boolean isActive = "active".equals(account.getStatus());

        // ======================================================
        // LOGIC RIÊNG CHO TỪNG LOẠI
        // ======================================================

        if ("saving".equals(type)) {
            // --- SỔ TIẾT KIỆM ---
            holder.tvAccountType.setText("SỔ TIẾT KIỆM");
            holder.tvAccountType.setTextColor(0xFF388E3C); // Xanh lá
            holder.tvExtraInfo.setVisibility(View.VISIBLE);

            double rate = account.getAppliedInterestRate() * 100;
            StringBuilder info = new StringBuilder();
            info.append("Lãi suất: ").append(String.format("%.1f", rate)).append("%/năm");
            info.append(account.isMonthlyInterest() ? " (Trả hàng tháng)" : " (Trả cuối kỳ)");

            // [QUAN TRỌNG] THÊM LẠI LOGIC TÍNH LÃI DỰ KIẾN
            double principal = account.getBalance();
            double totalProfit = principal * account.getAppliedInterestRate() * ((double) account.getTerm() / 12);

            info.append("\n"); // Xuống dòng
            if (account.isMonthlyInterest()) {
                double monthly = totalProfit / account.getTerm();
                info.append("Lãi dự kiến: ").append(MoneyUtils.formatVND(monthly)).append("/tháng");
            } else {
                info.append("Lãi dự kiến: ").append(MoneyUtils.formatVND(totalProfit));
            }

            if (account.getMaturityDate() != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                info.append("\nĐáo hạn: ").append(sdf.format(account.getMaturityDate().toDate()));
            }
            if ("closed".equals(account.getStatus())) info.append("\n[ĐÃ TẤT TOÁN]");

            holder.tvExtraInfo.setText(info.toString());

            // Nút bấm: Màu CAM cho Tất toán
            if (listener != null && isActive) {
                holder.btnAction.setVisibility(View.VISIBLE);
                holder.btnAction.setText("TẤT TOÁN");
                holder.btnAction.setBackgroundColor(0xFFFF5722); // Màu Cam
                holder.btnAction.setOnClickListener(v -> listener.onSettleClick(account));
            } else {
                holder.btnAction.setVisibility(View.GONE);
            }

        } else if ("mortgage".equals(type)) {
            // --- KHOẢN VAY ---
            holder.tvAccountType.setText("KHOẢN VAY");
            holder.tvAccountType.setTextColor(0xFFD32F2F); // Đỏ
            holder.tvExtraInfo.setVisibility(View.VISIBLE);

            String frequency = "/tháng";
            if ("bi_weekly_payment".equals(account.getInterestPaymentType())) {
                frequency = "/2 tuần";
            }
            String info = "Cần trả: " + MoneyUtils.formatVND(account.getMonthlyPayment()) + frequency +
                    "\nLãi suất vay: " + (account.getAppliedInterestRate()*100) + "%/năm";

            if ("closed".equals(account.getStatus())) info += "\n[ĐÃ TRẢ HẾT NỢ]";

            holder.tvExtraInfo.setText(info);

            // Nút bấm: Màu XANH cho Trả nợ
            if (listener != null && isActive) {
                holder.btnAction.setVisibility(View.VISIBLE);
                holder.btnAction.setText("TRẢ KỲ NÀY");
                holder.btnAction.setBackgroundColor(0xFF1976D2); // Màu Xanh dương
                holder.btnAction.setOnClickListener(v -> listener.onSettleClick(account));
            } else {
                holder.btnAction.setVisibility(View.GONE);
            }

        } else {
            // --- TÀI KHOẢN CHÍNH ---
            holder.tvExtraInfo.setVisibility(View.GONE);
            holder.btnAction.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() { return accountList.size(); }

    // [CẬP NHẬT] ViewHolder khớp với XML mới
    public static class AccountViewHolder extends RecyclerView.ViewHolder {
        TextView tvAccountType, tvBalance, tvAccountNumber, tvExtraInfo;
        Button btnAction; // Đổi tên từ btnSettle -> btnAction

        public AccountViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAccountType = itemView.findViewById(R.id.tvAccountType);
            tvBalance = itemView.findViewById(R.id.tvBalance);
            tvAccountNumber = itemView.findViewById(R.id.tvAccountNumber);
            tvExtraInfo = itemView.findViewById(R.id.tvExtraInfo);

            // Tìm đúng ID btnAction trong file XML
            btnAction = itemView.findViewById(R.id.btnAction);
        }
    }
}