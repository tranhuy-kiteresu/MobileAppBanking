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
import java.util.Date;
import java.util.List;

public class LoanActivity extends AppCompatActivity {

    private RecyclerView rvLoans;
    private AccountAdapter adapter;
    private List<Account> loanList;
    private FirebaseFirestore db;
    private Button btnRegisterLoan;
    private String uid;
    private Account checkingAccount;

    private TextView headerTitle;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_savings); // Dùng chung layout với Savings

        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            finish(); return;
        }

        rvLoans = findViewById(R.id.rvSavings); // ID chung
        btnRegisterLoan = findViewById(R.id.btnOpenSavings); // ID chung
        headerTitle = findViewById(R.id.header_title); // ID riêng
        headerTitle.setText("TÀI KHOẢN VAY");
        btnRegisterLoan.setText("ĐĂNG KÝ VAY MỚI");

        loanList = new ArrayList<>();
        // Lắng nghe sự kiện trả nợ
        adapter = new AccountAdapter(loanList, this::confirmRepayment);

        rvLoans.setLayoutManager(new LinearLayoutManager(this));
        rvLoans.setAdapter(adapter);

        btnRegisterLoan.setOnClickListener(v -> {
            startActivity(new Intent(LoanActivity.this, LoanRegistrationActivity.class));
        });

        loadCheckingAccountInfo();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadLoanAccounts();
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

    private void loadLoanAccounts() {
        db.collection("accounts")
                .whereEqualTo("ownerId", uid)
                .whereEqualTo("type", "mortgage") // Lấy khoản vay
                .whereEqualTo("status", "active") // Chỉ lấy khoản đang vay
                .get()
                .addOnSuccessListener(snapshots -> {
                    loanList.clear();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        loanList.add(doc.toObject(Account.class));
                    }
                    adapter.notifyDataSetChanged();
                });
    }

    // --- LOGIC TRẢ NỢ ---
    private void confirmRepayment(Account loanAcc) {
        if (checkingAccount == null) return;

        double amountToPay = loanAcc.getMonthlyPayment();
        double currentDebt = loanAcc.getBalance();

        // Nếu nợ ít hơn số phải trả định kỳ -> Chỉ trả nốt phần còn thiếu
        if (currentDebt < amountToPay) {
            amountToPay = currentDebt;
        }

        if (checkingAccount.getBalance() < amountToPay) {
            Toast.makeText(this, "Số dư tài khoản chính không đủ!", Toast.LENGTH_SHORT).show();
            return;
        }

        final double finalPay = amountToPay;

        new AlertDialog.Builder(this)
                .setTitle("Thanh toán khoản vay")
                .setMessage("Thanh toán kỳ này?\n\nSố tiền: " + MoneyUtils.formatVND(finalPay) +
                        "\nTừ tài khoản: " + checkingAccount.getAccountNumber())
                .setPositiveButton("Thanh toán", (dialog, which) -> processRepayment(loanAcc, finalPay))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void processRepayment(Account loanAcc, double amount) {
        String transId = String.valueOf(System.currentTimeMillis());
        Timestamp now = new Timestamp(new Date());

        Transaction transaction = new Transaction(
                transId,
                checkingAccount.getAccountNumber(),
                "BANK_COLLECTION",
                amount,
                "Thanh toán khoản vay (" + loanAcc.getAccountNumber() + ")",
                now,
                "loan_repayment"
        );

        // Set ID để hiện lịch sử (Sender là mình -> Màu đỏ)
        transaction.setSenderId(uid);
        transaction.setReceiverId("SYSTEM_BANK");
        transaction.setReceiverName("Ngân hàng (Thu nợ)");

        db.runBatch(batch -> {
            // 1. Trừ tiền TK Chính
            double newCheckingBalance = checkingAccount.getBalance() - amount;
            batch.update(db.collection("accounts").document(checkingAccount.getAccountNumber()), "balance", newCheckingBalance);

            // 2. Giảm dư nợ
            double newLoanBalance = loanAcc.getBalance() - amount;
            // Nếu trả hết -> Đóng sổ
            if (newLoanBalance <= 1000) { // Sai số nhỏ coi như hết
                newLoanBalance = 0;
                batch.update(db.collection("accounts").document(loanAcc.getAccountNumber()), "status", "closed");
            }
            batch.update(db.collection("accounts").document(loanAcc.getAccountNumber()), "balance", newLoanBalance);

            // 3. Lưu lịch sử
            batch.set(db.collection("transactions").document(transId), transaction);

        }).addOnSuccessListener(aVoid -> {
            Toast.makeText(this, "Thanh toán thành công!", Toast.LENGTH_SHORT).show();
            loadLoanAccounts();
            checkingAccount.setBalance(checkingAccount.getBalance() - amount);
        }).addOnFailureListener(e -> {
            Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }
}