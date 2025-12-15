package com.example.myapplication.ui.customer;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.Transaction;
import com.example.myapplication.utils.MoneyUtils;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Calendar;
import java.util.Date;
import java.util.Random;

public class OpenSavingsActivity extends AppCompatActivity {

    private TextView tvCheckingBalance, tvProfit, tvProfitLabel;
    private EditText etAmount;
    private RadioGroup rgTerms, rgPaymentType;
    private RadioButton rb3, rb6, rb12, rbPayMonthly, rbPayEndTerm;
    private Button btnConfirm;

    private FirebaseFirestore db;
    private String uid;
    private Account checkingAccount;

    // Mặc định lưu giá trị thực (VD: 5.5 nghĩa là 5.5%)
    private double rate3 = 3.5;
    private double rate6 = 5.5;
    private double rate12 = 7.0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_open_savings);

        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            finish(); return;
        }

        initViews();
        loadInterestRates();
        loadCheckingAccount();

        etAmount.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { calculateProfit(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        rgTerms.setOnCheckedChangeListener((group, checkedId) -> calculateProfit());
        rgPaymentType.setOnCheckedChangeListener((group, checkedId) -> calculateProfit());

        btnConfirm.setOnClickListener(v -> handleOpenSavings());
    }

    private void initViews() {
        tvCheckingBalance = findViewById(R.id.tvCheckingBalance);
        tvProfit = findViewById(R.id.tvProfit);
        tvProfitLabel = findViewById(R.id.tvProfitLabel);
        etAmount = findViewById(R.id.etAmount);

        rgTerms = findViewById(R.id.rgTerms);
        rb3 = findViewById(R.id.rb3Month);
        rb6 = findViewById(R.id.rb6Month);
        rb12 = findViewById(R.id.rb12Month);

        rgPaymentType = findViewById(R.id.rgPaymentType);
        rbPayEndTerm = findViewById(R.id.rbPayEndTerm);
        rbPayMonthly = findViewById(R.id.rbPayMonthly);

        btnConfirm = findViewById(R.id.btnConfirmOpen);
    }

    // [CẬP NHẬT] Đường dẫn mới và logic hiển thị mới
    private void loadInterestRates() {
        db.collection("system_config").document("savings_rates").get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        Double r3 = document.getDouble("term_3_months");
                        Double r6 = document.getDouble("term_6_months");
                        Double r12 = document.getDouble("term_12_months");

                        if (r3 != null) rate3 = r3;
                        if (r6 != null) rate6 = r6;
                        if (r12 != null) rate12 = r12;

                        // Hiển thị trực tiếp con số từ DB (VD: 5.5%)
                        // Không nhân 100 nữa vì Officer nhập 5.5 thì lưu 5.5
                        rb3.setText(String.format("3 Tháng - %.1f%%/năm", rate3));
                        rb6.setText(String.format("6 Tháng - %.1f%%/năm", rate6));
                        rb12.setText(String.format("12 Tháng - %.1f%%/năm", rate12));
                    }
                });
    }

    private void loadCheckingAccount() {
        db.collection("accounts")
                .whereEqualTo("ownerId", uid)
                .whereEqualTo("type", "checking")
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        checkingAccount = snapshots.getDocuments().get(0).toObject(Account.class);
                        if (checkingAccount != null) {
                            tvCheckingBalance.setText("Số dư khả dụng: " + MoneyUtils.formatVND(checkingAccount.getBalance()));
                        }
                    } else {
                        tvCheckingBalance.setText("Không tìm thấy tài khoản chính");
                        btnConfirm.setEnabled(false);
                    }
                });
    }

    private void calculateProfit() {
        String amountStr = etAmount.getText().toString();
        if (amountStr.isEmpty()) {
            tvProfit.setText("0 đ");
            return;
        }

        double amount = Double.parseDouble(amountStr);
        double currentRate = 0;
        int months = 0;

        if (rb3.isChecked()) { currentRate = rate3; months = 3; }
        else if (rb6.isChecked()) { currentRate = rate6; months = 6; }
        else if (rb12.isChecked()) { currentRate = rate12; months = 12; }

        if (months > 0) {
            // [CẬP NHẬT] Chia cho 100 vì currentRate đang là số thường (VD: 5.5)
            double decimalRate = currentRate / 100.0;

            double totalProfit = amount * decimalRate * ((double) months / 12);

            if (rbPayMonthly.isChecked()) {
                double monthlyProfit = totalProfit / months;
                tvProfitLabel.setText("LÃI NHẬN MỖI THÁNG");
                tvProfit.setText(MoneyUtils.formatVND(monthlyProfit) + "/tháng");
            } else {
                tvProfitLabel.setText("TỔNG LÃI CUỐI KỲ");
                tvProfit.setText(MoneyUtils.formatVND(totalProfit));
            }
        }
    }

    private void handleOpenSavings() {
        if (checkingAccount == null) return;

        String amountStr = etAmount.getText().toString();
        if (amountStr.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập số tiền", Toast.LENGTH_SHORT).show();
            return;
        }

        double amount = Double.parseDouble(amountStr);

        if (amount < 100000) {
            Toast.makeText(this, "Số tiền tối thiểu 100.000đ", Toast.LENGTH_SHORT).show();
            return;
        }
        if (amount > checkingAccount.getBalance()) {
            Toast.makeText(this, "Số dư không đủ", Toast.LENGTH_SHORT).show();
            return;
        }

        double selectedRate = 0;
        int selectedTerm = 0;
        if (rb3.isChecked()) { selectedRate = rate3; selectedTerm = 3; }
        else if (rb6.isChecked()) { selectedRate = rate6; selectedTerm = 6; }
        else if (rb12.isChecked()) { selectedRate = rate12; selectedTerm = 12; }
        else {
            Toast.makeText(this, "Vui lòng chọn kỳ hạn", Toast.LENGTH_SHORT).show();
            return;
        }

        btnConfirm.setEnabled(false);

        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.MONTH, selectedTerm);
        Timestamp maturityDate = new Timestamp(calendar.getTime());
        Timestamp now = new Timestamp(new Date());

        String newSavingNumber = "20" + (10000000 + new Random().nextInt(90000000));
        String paymentType = rbPayMonthly.isChecked() ? "monthly" : "end_of_term";

        // [QUAN TRỌNG] Lưu vào Account thì phải lưu dạng Decimal (0.055) cho chuẩn hệ thống
        double rateForAccount = selectedRate / 100.0;

        Account savingAccount = new Account(
                newSavingNumber,
                uid,
                "saving",
                amount,
                rateForAccount, // Lưu 0.055
                0,
                selectedTerm,
                maturityDate,
                paymentType,
                now
        );

        String transactionId = String.valueOf(System.currentTimeMillis());
        String content = "Mở sổ tiết kiệm (" + selectedTerm + " tháng - " +
                (paymentType.equals("monthly") ? "Trả lãi tháng" : "Trả lãi cuối kỳ") + ")";

        Transaction transaction = new Transaction(
                transactionId,
                checkingAccount.getAccountNumber(),
                newSavingNumber,
                amount,
                content,
                now,
                "saving_deposit"
        );
        transaction.setSenderId(uid);
        transaction.setReceiverId(uid);
        transaction.setReceiverName("Tài khoản Tiết kiệm");

        db.runBatch(batch -> {
            double newBalance = checkingAccount.getBalance() - amount;
            batch.update(db.collection("accounts").document(checkingAccount.getAccountNumber()), "balance", newBalance);
            batch.set(db.collection("accounts").document(newSavingNumber), savingAccount);
            batch.set(db.collection("transactions").document(transactionId), transaction);
        }).addOnSuccessListener(aVoid -> {
            Toast.makeText(this, "Mở sổ thành công!", Toast.LENGTH_SHORT).show();
            finish();
        }).addOnFailureListener(e -> {
            btnConfirm.setEnabled(true);
            Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }
}