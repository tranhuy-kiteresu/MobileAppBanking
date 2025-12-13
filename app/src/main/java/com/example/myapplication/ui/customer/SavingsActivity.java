package com.example.myapplication.ui.customer;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.adapter.AccountAdapter;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.Transaction;
import com.example.myapplication.utils.MoneyUtils;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class SavingsActivity extends AppCompatActivity {

    private RecyclerView rvSavings;
    private AccountAdapter adapter;
    private List<Account> savingsList;
    private FirebaseFirestore db;
    private Button btnOpenSavings;
    private String uid;

    private Account checkingAccount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_savings);

        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            finish(); return;
        }

        rvSavings = findViewById(R.id.rvSavings);
        btnOpenSavings = findViewById(R.id.btnOpenSavings);

        savingsList = new ArrayList<>();

        adapter = new AccountAdapter(savingsList, this::confirmSettle);

        rvSavings.setLayoutManager(new LinearLayoutManager(this));
        rvSavings.setAdapter(adapter);

        btnOpenSavings.setOnClickListener(v -> {
            startActivity(new Intent(SavingsActivity.this, OpenSavingsActivity.class));
        });

        loadCheckingAccountInfo();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadSavingsAccounts();
    }

    private void loadCheckingAccountInfo() {
        db.collection("accounts")
                .whereEqualTo("ownerId", uid)
                .whereEqualTo("type", "checking")
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        checkingAccount = snapshots.getDocuments().get(0).toObject(Account.class);
                    }
                });
    }

    private void loadSavingsAccounts() {
        db.collection("accounts")
                .whereEqualTo("ownerId", uid)
                .whereEqualTo("type", "saving")
                .whereEqualTo("status", "active") // [QUAN TRỌNG] Chỉ lấy sổ đang hoạt động
                .get()
                .addOnSuccessListener(snapshots -> {
                    savingsList.clear();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Account acc = doc.toObject(Account.class);
                        savingsList.add(acc);
                        checkAndPayPeriodicInterest(acc);
                    }
                    adapter.notifyDataSetChanged();
                });
    }

    // Logic trả lãi định kỳ
    private void checkAndPayPeriodicInterest(Account savingAccount) {
        if (!savingAccount.isMonthlyInterest()) return;
        if (checkingAccount == null) return;

        Date now = new Date();
        Date lastPayDate = savingAccount.getLastInterestDate() != null ? savingAccount.getLastInterestDate().toDate() : new Date();
        Date maturityDate = savingAccount.getMaturityDate().toDate();

        if (now.after(maturityDate)) return;

        int monthsPending = getMonthsDifference(lastPayDate, now);

        if (monthsPending > 0) {
            double profitPerMonth = savingAccount.getBalance() * savingAccount.getAppliedInterestRate() / 12;
            double totalPay = profitPerMonth * monthsPending;
            payInterestToChecking(savingAccount, totalPay, monthsPending);
        }
    }

    private int getMonthsDifference(Date startDate, Date endDate) {
        Calendar start = Calendar.getInstance(); start.setTime(startDate);
        Calendar end = Calendar.getInstance(); end.setTime(endDate);
        int diffYear = end.get(Calendar.YEAR) - start.get(Calendar.YEAR);
        int diffMonth = diffYear * 12 + end.get(Calendar.MONTH) - start.get(Calendar.MONTH);
        if (end.get(Calendar.DAY_OF_MONTH) < start.get(Calendar.DAY_OF_MONTH)) {
            diffMonth--;
        }
        return diffMonth;
    }

    private void payInterestToChecking(Account savingAcc, double amount, int monthsCount) {
        String transId = String.valueOf(System.currentTimeMillis());
        Timestamp now = new Timestamp(new Date());

        Transaction transaction = new Transaction(
                transId,
                savingAcc.getAccountNumber(),
                checkingAccount.getAccountNumber(),
                amount,
                "Trả lãi định kỳ (" + monthsCount + " tháng)",
                now,
                "interest_payment"
        );
        transaction.setSenderId("SYSTEM_INT");
        transaction.setReceiverId(uid);
        transaction.setReceiverName("Tài khoản chính");

        db.runBatch(batch -> {
            double newBalance = checkingAccount.getBalance() + amount;
            batch.update(db.collection("accounts").document(checkingAccount.getAccountNumber()), "balance", newBalance);
            batch.update(db.collection("accounts").document(savingAcc.getAccountNumber()), "lastInterestDate", now);
            batch.set(db.collection("transactions").document(transId), transaction);
        }).addOnSuccessListener(aVoid -> {
            Toast.makeText(this, "Bạn vừa nhận lãi định kỳ: " + MoneyUtils.formatVND(amount), Toast.LENGTH_LONG).show();
            checkingAccount.setBalance(checkingAccount.getBalance() + amount);
        });
    }

    // Logic tính toán Tất toán (Đã fix lỗi tính lãi)
    private void confirmSettle(Account savingAcc) {
        if (checkingAccount == null) {
            Toast.makeText(this, "Đang tải thông tin tài khoản...", Toast.LENGTH_SHORT).show();
            return;
        }

        Date today = new Date();
        boolean isMaturity = savingAcc.getMaturityDate() != null && today.after(savingAcc.getMaturityDate().toDate());

        double principal = savingAcc.getBalance();
        double interest = 0;

        if (savingAcc.isMonthlyInterest()) {
            interest = 0;
        } else {
            if (isMaturity) {
                // Đúng hạn
                interest = principal * savingAcc.getAppliedInterestRate() * ((double) savingAcc.getTerm() / 12);
            } else {
                // Rút trước hạn: Tính theo ngày thực tế
                Date startDate = savingAcc.getLastInterestDate() != null ? savingAcc.getLastInterestDate().toDate() : new Date();
                long diffInMillis = today.getTime() - startDate.getTime();
                long daysDiff = TimeUnit.DAYS.convert(diffInMillis, TimeUnit.MILLISECONDS);
                if (daysDiff < 0) daysDiff = 0;

                // Lãi không kỳ hạn 0.1%/năm theo ngày thực
                interest = principal * 0.001 * ((double) daysDiff / 365);
            }
        }

        long finalInterest = Math.round(interest);
        long totalReceived = (long)principal + finalInterest;

        String msg = isMaturity ? "Sổ đã đến hạn tất toán." : "CẢNH BÁO: Rút trước hạn chỉ hưởng lãi không kỳ hạn theo số ngày thực gửi.";

        new AlertDialog.Builder(this)
                .setTitle("Xác nhận tất toán")
                .setMessage(msg + "\n\nGốc: " + MoneyUtils.formatVND(principal) +
                        "\nLãi thực nhận: " + MoneyUtils.formatVND(finalInterest) +
                        "\nTỔNG NHẬN VỀ: " + MoneyUtils.formatVND(totalReceived))
                .setPositiveButton("Đồng ý", (dialog, which) -> processPayout(savingAcc, totalReceived))
                .setNegativeButton("Hủy", null)
                .show();
    }

    // Logic thực hiện Tất toán (Soft Delete)
    private void processPayout(Account savingAcc, double amount) {
        String transId = String.valueOf(System.currentTimeMillis());
        Timestamp now = new Timestamp(new Date());

        Transaction transaction = new Transaction(
                transId,
                savingAcc.getAccountNumber(),
                checkingAccount.getAccountNumber(),
                amount,
                "Tất toán sổ tiết kiệm (" + savingAcc.getAccountNumber() + ")",
                now,
                "saving_payout"
        );

        transaction.setSenderId("SYSTEM_SAVING"); // Sender hệ thống để hiện màu xanh
        transaction.setReceiverId(uid);
        transaction.setBankName("NOVA BANK");
        transaction.setReceiverName("Tài khoản chính");

        db.runBatch(batch -> {
            // [THAY ĐỔI LỚN] Không xóa, chỉ đổi trạng thái thành closed và set tiền về 0
            batch.update(db.collection("accounts").document(savingAcc.getAccountNumber()), "status", "closed");
            batch.update(db.collection("accounts").document(savingAcc.getAccountNumber()), "balance", 0);

            // Cộng tiền Checking
            double newBalance = checkingAccount.getBalance() + amount;
            batch.update(db.collection("accounts").document(checkingAccount.getAccountNumber()), "balance", newBalance);

            // Lưu lịch sử
            batch.set(db.collection("transactions").document(transId), transaction);

        }).addOnSuccessListener(aVoid -> {
            Toast.makeText(this, "Tất toán thành công! Tiền đã về tài khoản.", Toast.LENGTH_LONG).show();
            loadSavingsAccounts();
            checkingAccount.setBalance(checkingAccount.getBalance() + amount);
        }).addOnFailureListener(e -> {
            Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }
}