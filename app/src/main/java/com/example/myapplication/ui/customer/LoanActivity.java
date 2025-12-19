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
import com.google.firebase.firestore.DocumentReference; // [MỚI] Import thêm cái này
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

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
        setContentView(R.layout.activity_savings); // Vẫn dùng layout chung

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
        rvLoans = findViewById(R.id.rvSavings);
        btnRegisterLoan = findViewById(R.id.btnOpenSavings);
        headerTitle = findViewById(R.id.header_title);

        if (headerTitle != null) headerTitle.setText("QUẢN LÝ KHOẢN VAY");
        btnRegisterLoan.setText("ĐĂNG KÝ VAY MỚI");

        loanList = new ArrayList<>();

        // Khởi tạo Adapter với 2 hành động
        adapter = new AccountAdapter(loanList, new AccountAdapter.OnAccountActionListener() {
            @Override
            public void onPayInstallment(Account account) {
                // Nút Xanh: Trả góp kỳ này (Cộng dồn ngày)
                handlePayInstallment(account);
            }

            @Override
            public void onSettle(Account account) {
                // Nút Cam: Tất toán hết (Đóng sổ)
                handleFullSettlement(account);
            }
        });

        rvLoans.setLayoutManager(new LinearLayoutManager(this));
        rvLoans.setAdapter(adapter);

        btnRegisterLoan.setOnClickListener(v -> {
            startActivity(new Intent(LoanActivity.this, LoanRegistrationActivity.class));
        });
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
                .whereEqualTo("type", "mortgage")
                .whereEqualTo("status", "active")
                .get()
                .addOnSuccessListener(snapshots -> {
                    loanList.clear();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        loanList.add(doc.toObject(Account.class));
                    }
                    adapter.notifyDataSetChanged();
                });
    }

    // =========================================================
    // LOGIC 1: TRẢ GÓP THÔNG MINH (CỘNG DỒN NGÀY)
    // =========================================================
    private void handlePayInstallment(Account loanAcc) {
        if (checkingAccount == null) return;

        double amountToPay = loanAcc.getMonthlyPayment();
        if (loanAcc.getBalance() < amountToPay) amountToPay = loanAcc.getBalance();

        if (checkingAccount.getBalance() < amountToPay) {
            Toast.makeText(this, "Số dư tài khoản chính không đủ!", Toast.LENGTH_SHORT).show();
            return;
        }

        final double finalAmount = amountToPay;
        new AlertDialog.Builder(this)
                .setTitle("Thanh toán kỳ này")
                .setMessage("Số tiền: " + MoneyUtils.formatVND(finalAmount) +
                        "\n(Hạn trả nợ sẽ được cộng dồn thêm 1 kỳ)")
                .setPositiveButton("Thanh toán", (dialog, which) -> processInstallment(loanAcc, finalAmount))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void processInstallment(Account loanAcc, double amount) {
        // 1. Tính ngày hạn mới (Logic cũ giữ nguyên)
        Calendar calendar = Calendar.getInstance();
        Date baseDate = (loanAcc.getLastInterestDate() != null) ?
                loanAcc.getLastInterestDate().toDate() :
                (loanAcc.getCreatedDate() != null ? loanAcc.getCreatedDate().toDate() : new Date());

        if (new Date().after(baseDate)) {
            calendar.setTime(new Date()); // Quá hạn -> Reset về hôm nay
        } else {
            calendar.setTime(baseDate); // Chưa quá hạn -> Cộng dồn
        }

        if ("bi_weekly_payment".equals(loanAcc.getInterestPaymentType())) {
            calendar.add(Calendar.WEEK_OF_YEAR, 2);
        } else {
            calendar.add(Calendar.MONTH, 1);
        }
        Timestamp newDueDate = new Timestamp(calendar.getTime());

        // 2. Tạo Transaction Log & Update Firebase (ĐÃ SỬA)
        // [FIX] Dùng DocumentReference để lấy ID chuẩn
        DocumentReference transRef = db.collection("transactions").document();
        String transId = transRef.getId();

        String desc = "THU NO GOC LAI VAY - HD " + loanAcc.getAccountNumber();

        Transaction transaction = new Transaction(
                transId,
                checkingAccount.getAccountNumber(),
                "LOAN_SYSTEM",
                amount,
                desc,
                new Timestamp(new Date()),
                "loan_payment"
        );

        // [FIX] Bổ sung senderId/receiverId để hiện lịch sử
        transaction.setSenderId(uid);
        transaction.setReceiverId("BANK");
        transaction.setReceiverName("NOVA BANK (Tín dụng)");

        db.runBatch(batch -> {
            // Trừ tiền TK chính
            batch.update(db.collection("accounts").document(checkingAccount.getAccountNumber()),
                    "balance", checkingAccount.getBalance() - amount);

            // Trừ dư nợ vay
            double newLoanBal = loanAcc.getBalance() - amount;
            if (newLoanBal < 0) newLoanBal = 0;
            batch.update(db.collection("accounts").document(loanAcc.getAccountNumber()), "balance", newLoanBal);
            batch.update(db.collection("accounts").document(loanAcc.getAccountNumber()), "lastInterestDate", newDueDate);

            if (newLoanBal == 0) batch.update(db.collection("accounts").document(loanAcc.getAccountNumber()), "status", "closed");

            // Lưu giao dịch
            batch.set(transRef, transaction);

        }).addOnSuccessListener(aVoid -> {
            String dateStr = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(calendar.getTime());
            Toast.makeText(this, "Thanh toán thành công! Hạn mới: " + dateStr, Toast.LENGTH_LONG).show();
            checkingAccount.setBalance(checkingAccount.getBalance() - amount);
            loadLoanAccounts();
        });
    }

    // =========================================================
    // LOGIC 2: TẤT TOÁN TOÀN BỘ (ĐÓNG KHOẢN VAY)
    // =========================================================
    private void handleFullSettlement(Account loanAcc) {
        if (checkingAccount == null) return;
        double totalDebt = loanAcc.getBalance();

        if (checkingAccount.getBalance() < totalDebt) {
            Toast.makeText(this, "Số dư không đủ để tất toán!", Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("TẤT TOÁN KHOẢN VAY")
                .setMessage("Trả toàn bộ dư nợ: " + MoneyUtils.formatVND(totalDebt) +
                        "\n\nTài khoản vay sẽ được ĐÓNG sau giao dịch này.")
                .setPositiveButton("Xác nhận", (dialog, which) -> processFullSettlement(loanAcc, totalDebt))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void processFullSettlement(Account loanAcc, double amount) {
        // [FIX] Dùng DocumentReference lấy ID
        DocumentReference transRef = db.collection("transactions").document();
        String transId = transRef.getId();

        String desc = "TAT TOAN HOP DONG VAY TIEU DUNG - HD " + loanAcc.getAccountNumber();

        Transaction transaction = new Transaction(
                transId,
                checkingAccount.getAccountNumber(),
                "LOAN_SYSTEM",
                amount,
                desc,
                new Timestamp(new Date()),
                "loan_settle"
        );

        // [FIX] Bổ sung senderId
        transaction.setSenderId(uid);
        transaction.setReceiverId("BANK");
        transaction.setReceiverName("NOVA BANK (Tất toán)");

        db.runBatch(batch -> {
            batch.update(db.collection("accounts").document(checkingAccount.getAccountNumber()),
                    "balance", checkingAccount.getBalance() - amount);
            batch.update(db.collection("accounts").document(loanAcc.getAccountNumber()), "balance", 0);
            batch.update(db.collection("accounts").document(loanAcc.getAccountNumber()), "status", "closed");

            // Lưu giao dịch
            batch.set(transRef, transaction);

        }).addOnSuccessListener(aVoid -> {
            Toast.makeText(this, "Chúc mừng! Bạn đã sạch nợ.", Toast.LENGTH_LONG).show();
            checkingAccount.setBalance(checkingAccount.getBalance() - amount);
            loadLoanAccounts();
        });
    }
}