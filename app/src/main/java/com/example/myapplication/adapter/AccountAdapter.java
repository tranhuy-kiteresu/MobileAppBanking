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

    // Biến trạng thái hiển thị số dư (Mặc định là false - Ẩn)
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

    // Hàm cập nhật trạng thái hiển thị từ Activity
    public void setShowBalance(boolean isShow) {
        this.isShowBalance = isShow;
        notifyDataSetChanged(); // Vẽ lại toàn bộ list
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

        String type = account.getType() != null ? account.getType() : "unknown";
        String typeDisplay = "";

        // Xác định loại tài khoản để hiển thị tên
        if ("saving".equals(type)) typeDisplay = "SỔ TIẾT KIỆM";
        else if ("mortgage".equals(type)) typeDisplay = "KHOẢN VAY";
        else typeDisplay = "TÀI KHOẢN CHÍNH";

        holder.tvAccountType.setText(typeDisplay);

        // --- [LOGIC MỚI] XỬ LÝ ẨN/HIỆN SỐ DƯ ---
        if ("checking".equals(type)) {
            // Nếu là Checking -> Phụ thuộc vào nút con mắt (isShowBalance)
            if (isShowBalance) {
                holder.tvBalance.setText(MoneyUtils.formatVND(account.getBalance()));
            } else {
                holder.tvBalance.setText("******");
            }
        } else {
            // Nếu là Saving hoặc Mortgage -> LUÔN LUÔN HIỆN TIỀN
            holder.tvBalance.setText(MoneyUtils.formatVND(account.getBalance()));
        }
        // ---------------------------------------

        boolean isActive = "active".equals(account.getStatus());

        // --- Logic hiển thị chi tiết Sổ tiết kiệm ---
        if ("saving".equals(type)) {
            holder.tvExtraInfo.setVisibility(View.VISIBLE);
            double rate = account.getAppliedInterestRate() * 100;
            StringBuilder info = new StringBuilder();
            info.append("Lãi suất: ").append(String.format("%.1f", rate)).append("%/năm");
            info.append(account.isMonthlyInterest() ? " (Trả hàng tháng)" : " (Trả cuối kỳ)");

            if (account.getMaturityDate() != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                info.append("\nĐáo hạn: ").append(sdf.format(account.getMaturityDate().toDate()));
            }
            if ("closed".equals(account.getStatus())) info.append("\n[ĐÃ TẤT TOÁN]");

            holder.tvExtraInfo.setText(info.toString());

            if (listener != null && isActive) {
                holder.btnSettle.setVisibility(View.VISIBLE);
                holder.btnSettle.setText("TẤT TOÁN");
                holder.btnSettle.setOnClickListener(v -> listener.onSettleClick(account));
            } else {
                holder.btnSettle.setVisibility(View.GONE);
            }

        }
        // --- Logic hiển thị chi tiết Khoản vay ---
        else if ("mortgage".equals(type)) {
            holder.tvExtraInfo.setVisibility(View.VISIBLE);
            String frequency = "/tháng";
            if ("bi_weekly_payment".equals(account.getInterestPaymentType())) {
                frequency = "/2 tuần";
            }
            String info = "Cần trả: " + MoneyUtils.formatVND(account.getMonthlyPayment()) + frequency +
                    "\nLãi suất vay: " + (account.getAppliedInterestRate()*100) + "%/năm";

            if ("closed".equals(account.getStatus())) info += "\n[ĐÃ TRẢ HẾT NỢ]";

            holder.tvExtraInfo.setText(info);

            if (listener != null && isActive) {
                holder.btnSettle.setVisibility(View.VISIBLE);
                holder.btnSettle.setText("TRẢ KỲ NÀY");
                holder.btnSettle.setOnClickListener(v -> listener.onSettleClick(account));
            } else {
                holder.btnSettle.setVisibility(View.GONE);
            }

        } else {
            // Checking Account -> Không hiện nút hay thông tin thêm
            holder.tvExtraInfo.setVisibility(View.GONE);
            holder.btnSettle.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() { return accountList.size(); }

    public static class AccountViewHolder extends RecyclerView.ViewHolder {
        TextView tvAccountType, tvBalance, tvAccountNumber, tvExtraInfo;
        Button btnSettle;

        public AccountViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAccountType = itemView.findViewById(R.id.tvAccountType);
            tvBalance = itemView.findViewById(R.id.tvBalance);
            tvAccountNumber = itemView.findViewById(R.id.tvAccountNumber);
            tvExtraInfo = itemView.findViewById(R.id.tvExtraInfo);
            btnSettle = itemView.findViewById(R.id.btnSettle);
        }
    }
}