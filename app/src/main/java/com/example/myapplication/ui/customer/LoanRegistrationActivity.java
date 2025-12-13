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

public class LoanRegistrationActivity extends AppCompatActivity {

    private EditText etLoanAmount;
    private RadioGroup rgLoanTerms, rgRepaymentSchedule;
    private RadioButton rb12, rb24, rb36;
    private RadioButton rbPayMonthly, rbPayBiWeekly;
    private TextView tvPaymentAmount, tvPaymentLabel;
    private Button btnConfirm;

    private FirebaseFirestore db;
    private String uid;
    private Account checkingAccount;

    // Lãi suất vay: 12%/năm
    private double yearlyInterestRate = 0.12;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_loan_registration);

        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            finish(); return;
        }

        initViews();
        loadCheckingAccount();

        // Sự kiện nhập tiền
        etLoanAmount.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { calculateRepayment(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        // Sự kiện chọn
        rgLoanTerms.setOnCheckedChangeListener((group, checkedId) -> calculateRepayment());
        rgRepaymentSchedule.setOnCheckedChangeListener((group, checkedId) -> calculateRepayment());

        btnConfirm.setOnClickListener(v -> handleLoanRegistration());
    }

    private void initViews() {
        etLoanAmount = findViewById(R.id.etLoanAmount);
        rgLoanTerms = findViewById(R.id.rgLoanTerms);
        rb12 = findViewById(R.id.rb12Month);
        rb24 = findViewById(R.id.rb24Month);
        rb36 = findViewById(R.id.rb36Month);

        rgRepaymentSchedule = findViewById(R.id.rgRepaymentSchedule);
        rbPayMonthly = findViewById(R.id.rbPayMonthly);
        rbPayBiWeekly = findViewById(R.id.rbPayBiWeekly);

        tvPaymentAmount = findViewById(R.id.tvPaymentAmount);
        tvPaymentLabel = findViewById(R.id.tvPaymentLabel);
        btnConfirm = findViewById(R.id.btnConfirmLoan);
    }

    private void loadCheckingAccount() {
        db.collection("accounts")
                .whereEqualTo("ownerId", uid)
                .whereEqualTo("type", "checking")
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        checkingAccount = snapshots.getDocuments().get(0).toObject(Account.class);
                    } else {
                        Toast.makeText(this, "Không tìm thấy tài khoản để giải ngân", Toast.LENGTH_SHORT).show();
                        btnConfirm.setEnabled(false);
                    }
                });
    }

    // --- LOGIC TÍNH TOÁN NIÊN KIM (ANNUITY) ---
    private void calculateRepayment() {
        String amountStr = etLoanAmount.getText().toString();
        if (amountStr.isEmpty()) {
            tvPaymentAmount.setText("0 đ");
            return;
        }

        double principal = Double.parseDouble(amountStr);
        int monthsTerm = 0;

        if (rb12.isChecked()) monthsTerm = 12;
        else if (rb24.isChecked()) monthsTerm = 24;
        else if (rb36.isChecked()) monthsTerm = 36;

        if (monthsTerm > 0) {
            double periodicPayment = 0;

            if (rbPayMonthly.isChecked()) {
                // TRƯỜNG HỢP 1: TRẢ HÀNG THÁNG
                tvPaymentLabel.setText("SỐ TIỀN TRẢ GÓP MỖI THÁNG");
                double monthlyRate = yearlyInterestRate / 12.0;

                // Công thức: P * (r * (1+r)^n) / ((1+r)^n - 1)
                periodicPayment = principal * (monthlyRate * Math.pow(1 + monthlyRate, monthsTerm))
                        / (Math.pow(1 + monthlyRate, monthsTerm) - 1);

            } else {
                // TRƯỜNG HỢP 2: TRẢ MỖI 2 TUẦN
                tvPaymentLabel.setText("SỐ TIỀN TRẢ MỖI 2 TUẦN");

                // 1 năm có 26 kỳ trả (52 tuần / 2)
                int biWeeklyPeriods = (int) ((monthsTerm / 12.0) * 26);
                double biWeeklyRate = yearlyInterestRate / 26.0;

                periodicPayment = principal * (biWeeklyRate * Math.pow(1 + biWeeklyRate, biWeeklyPeriods))
                        / (Math.pow(1 + biWeeklyRate, biWeeklyPeriods) - 1);
            }

            tvPaymentAmount.setText(MoneyUtils.formatVND(periodicPayment));
        }
    }

    private void handleLoanRegistration() {
        if (checkingAccount == null) return;

        String amountStr = etLoanAmount.getText().toString();
        if (amountStr.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập số tiền vay", Toast.LENGTH_SHORT).show();
            return;
        }

        double loanAmount = Double.parseDouble(amountStr);
        if (loanAmount < 1000000) {
            Toast.makeText(this, "Số tiền vay tối thiểu 1.000.000đ", Toast.LENGTH_SHORT).show();
            return;
        }

        int selectedTerm = 0;
        if (rb12.isChecked()) selectedTerm = 12;
        else if (rb24.isChecked()) selectedTerm = 24;
        else if (rb36.isChecked()) selectedTerm = 36;
        else {
            Toast.makeText(this, "Vui lòng chọn thời gian vay", Toast.LENGTH_SHORT).show();
            return;
        }

        btnConfirm.setEnabled(false);

        // 1. Tạo Account Vay (Mortgage)
        Timestamp now = new Timestamp(new Date());
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.MONTH, selectedTerm);
        Timestamp maturityDate = new Timestamp(calendar.getTime());

        String loanAccountNumber = "30" + (10000000 + new Random().nextInt(90000000));
        String scheduleType = rbPayMonthly.isChecked() ? "monthly_payment" : "bi_weekly_payment";

        // Lấy số tiền phải trả (parse từ textview cho chuẩn)
        String paymentText = tvPaymentAmount.getText().toString().replaceAll("[^\\d]", "");
        double periodicPayment = Double.parseDouble(paymentText);

        Account loanAccount = new Account(
                loanAccountNumber,
                uid,
                "mortgage",         // Loại tài khoản: Vay thế chấp
                loanAmount,         // Số dư: Là số nợ
                yearlyInterestRate,
                periodicPayment,    // Số tiền trả mỗi kỳ
                selectedTerm,
                maturityDate,
                scheduleType,       // Kiểu trả (Tháng hay 2 tuần)
                now
        );

        // 2. Tạo Giao dịch Giải ngân
        String transId = String.valueOf(System.currentTimeMillis());

        Transaction transaction = new Transaction(
                transId,
                "BANK_LOAN",                        // Nguồn: Ngân hàng
                checkingAccount.getAccountNumber(), // Đích: Tài khoản mình
                loanAmount,
                "Giải ngân khoản vay " + (rbPayMonthly.isChecked() ? "tháng" : "2 tuần"),
                now,
                "loan_disbursement"
        );

        // Cấu hình để hiện Màu Xanh trong lịch sử
        transaction.setSenderId("SYSTEM_BANK");
        transaction.setReceiverId(uid);
        transaction.setReceiverName("Tài khoản chính");
        transaction.setBankName("NOVA BANK");

        // 3. Lưu xuống DB
        db.runBatch(batch -> {
            // A. Cộng tiền vào TK Chính
            double newBalance = checkingAccount.getBalance() + loanAmount;
            batch.update(db.collection("accounts").document(checkingAccount.getAccountNumber()), "balance", newBalance);

            // B. Tạo sổ vay
            batch.set(db.collection("accounts").document(loanAccountNumber), loanAccount);

            // C. Lưu lịch sử
            batch.set(db.collection("transactions").document(transId), transaction);

        }).addOnSuccessListener(aVoid -> {
            Toast.makeText(this, "Giải ngân thành công!", Toast.LENGTH_LONG).show();
            finish();
        }).addOnFailureListener(e -> {
            btnConfirm.setEnabled(true);
            Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }
}