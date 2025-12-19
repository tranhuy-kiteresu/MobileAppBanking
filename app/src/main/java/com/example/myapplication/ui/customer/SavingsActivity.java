package com.example.myapplication.ui.customer;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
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
    private TextView headerTitle;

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

        initViews();
        loadCheckingAccountInfo();
    }

    private void initViews() {
        rvSavings = findViewById(R.id.rvSavings);
        btnOpenSavings = findViewById(R.id.btnOpenSavings);
        headerTitle = findViewById(R.id.header_title);

        if (headerTitle != null) headerTitle.setText("SỔ TIẾT KIỆM CỦA TÔI");
        btnOpenSavings.setText("MỞ SỔ TIẾT KIỆM");

        savingsList = new ArrayList<>();
        adapter = new AccountAdapter(savingsList, new AccountAdapter.OnAccountActionListener() {
            @Override
            public void onPayInstallment(Account account) { }

            @Override
            public void onSettle(Account account) {
                // [TÍNH NĂNG MỚI] Tất toán sổ
                confirmSavingSettlement(account);
            }
        });

        rvSavings.setLayoutManager(new LinearLayoutManager(this));
        rvSavings.setAdapter(adapter);

        btnOpenSavings.setOnClickListener(v -> {
            startActivity(new Intent(SavingsActivity.this, OpenSavingsActivity.class));
        });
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
                .whereEqualTo("status", "active")
                .get()
                .addOnSuccessListener(snapshots -> {
                    savingsList.clear();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Account acc = doc.toObject(Account.class);
                        savingsList.add(acc);
                        // [CODE CŨ ĐÃ KHÔI PHỤC] Kiểm tra trả lãi tự động
                        checkAndPayPeriodicInterest(acc);
                    }
                    adapter.notifyDataSetChanged();
                });
    }

    // [CODE CŨ ĐÃ KHÔI PHỤC] Logic kiểm tra lãi hàng tháng
    private void checkAndPayPeriodicInterest(Account savingAccount) {
        if (!savingAccount.isMonthlyInterest()) return;
        if (checkingAccount == null) return;

        Date now = new Date();
        Date lastPayDate = savingAccount.getLastInterestDate() != null ? savingAccount.getLastInterestDate().toDate() : savingAccount.getCreatedDate().toDate();
        Date maturityDate = savingAccount.getMaturityDate().toDate();

        if (now.after(maturityDate)) return;

        int monthsPending = getMonthsDifference(lastPayDate, now);

        if (monthsPending > 0) {
            double profitPerMonth = savingAccount.getBalance() * savingAccount.getAppliedInterestRate() / 12;
            double totalPay = profitPerMonth * monthsPending;
            payInterestToChecking(savingAccount, totalPay, monthsPending);
        }
    }

    // [CODE CŨ ĐÃ KHÔI PHỤC] Hàm tính tháng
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

    // [CODE CŨ ĐÃ KHÔI PHỤC] Trả lãi vào ví chính
    private void payInterestToChecking(Account savingAcc, double amount, int monthsCount) {
        String transId = String.valueOf(System.currentTimeMillis());
        Timestamp now = new Timestamp(new Date());

        Transaction transaction = new Transaction(
                transId, "SYSTEM_INT", checkingAccount.getAccountNumber(), amount,
                "Trả lãi định kỳ (" + monthsCount + " tháng)", now, "interest_payment"
        );
        transaction.setSenderId("BANK"); transaction.setReceiverId(uid);

        db.runBatch(batch -> {
            batch.update(db.collection("accounts").document(checkingAccount.getAccountNumber()),
                    "balance", checkingAccount.getBalance() + amount);
            batch.update(db.collection("accounts").document(savingAcc.getAccountNumber()),
                    "lastInterestDate", now);
            batch.set(db.collection("transactions").document(transId), transaction);
        }).addOnSuccessListener(aVoid -> {
            Toast.makeText(this, "Nhận lãi định kỳ: " + MoneyUtils.formatVND(amount), Toast.LENGTH_LONG).show();
            checkingAccount.setBalance(checkingAccount.getBalance() + amount);
        });
    }

    // [TÍNH NĂNG MỚI] Xử lý nút tất toán
    private void confirmSavingSettlement(Account savingAcc) {
        if (checkingAccount == null) return;
        Date today = new Date();
        boolean isMaturity = savingAcc.getMaturityDate() != null && today.after(savingAcc.getMaturityDate().toDate());

        double principal = savingAcc.getBalance();
        double interest = 0;

        if (!savingAcc.isMonthlyInterest()) {
            if (isMaturity) {
                interest = principal * savingAcc.getAppliedInterestRate() * ((double) savingAcc.getTerm() / 12);
            } else {
                Date startDate = savingAcc.getLastInterestDate() != null ? savingAcc.getLastInterestDate().toDate() : savingAcc.getCreatedDate().toDate();
                long diff = today.getTime() - startDate.getTime();
                long days = TimeUnit.DAYS.convert(diff, TimeUnit.MILLISECONDS);
                if (days < 0) days = 0;
                interest = principal * 0.001 * ((double) days / 365);
            }
        }

        long finalInterest = Math.round(interest);
        long totalReceived = (long)principal + finalInterest;

        new AlertDialog.Builder(this)
                .setTitle("TẤT TOÁN SỔ TIẾT KIỆM")
                .setMessage("Gốc: " + MoneyUtils.formatVND(principal) + "\nLãi: " + MoneyUtils.formatVND(finalInterest) +
                        "\nTỔNG: " + MoneyUtils.formatVND(totalReceived))
                .setPositiveButton("Rút tiền", (dialog, which) -> processSavingPayout(savingAcc, totalReceived))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void processSavingPayout(Account savingAcc, double amount) {
        String transId = String.valueOf(System.currentTimeMillis());
        Timestamp now = new Timestamp(new Date());
        Transaction transaction = new Transaction(transId, "NOVA BANK (SAVING)", checkingAccount.getAccountNumber(), amount,
                "Tất toán tiết kiệm sổ " + savingAcc.getAccountNumber(), now, "saving_payout");
        transaction.setSenderId("BANK"); transaction.setReceiverId(uid);

        db.runBatch(batch -> {
            batch.update(db.collection("accounts").document(checkingAccount.getAccountNumber()), "balance", checkingAccount.getBalance() + amount);
            batch.update(db.collection("accounts").document(savingAcc.getAccountNumber()), "balance", 0);
            batch.update(db.collection("accounts").document(savingAcc.getAccountNumber()), "status", "closed");
            batch.set(db.collection("transactions").document(transId), transaction);
        }).addOnSuccessListener(aVoid -> {
            Toast.makeText(this, "Tất toán thành công!", Toast.LENGTH_LONG).show();
            checkingAccount.setBalance(checkingAccount.getBalance() + amount);
            loadSavingsAccounts();
        });
    }
}