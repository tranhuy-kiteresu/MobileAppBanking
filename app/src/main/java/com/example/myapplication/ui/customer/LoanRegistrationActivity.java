package com.example.myapplication.ui.customer;

import android.app.AlertDialog;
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
import com.example.myapplication.model.Request; // Import Model Request mới
import com.example.myapplication.utils.MoneyUtils;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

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

    // --- [LOGIC MỚI] GỬI YÊU CẦU XÉT DUYỆT (THAY VÌ GIẢI NGÂN NGAY) ---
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

        // Lấy thông tin trả nợ từ giao diện
        String scheduleType = rbPayMonthly.isChecked() ? "monthly_payment" : "bi_weekly_payment";
        // Lấy số tiền trả định kỳ (đã tính toán ở trên)
        String paymentText = tvPaymentAmount.getText().toString().replaceAll("[^\\d]", "");
        double periodicPayment = Double.parseDouble(paymentText);

        btnConfirm.setEnabled(false);
        btnConfirm.setText("Đang gửi hồ sơ...");

        // 1. Đóng gói dữ liệu vay vào Map (Payload)
        Map<String, Object> loanDetails = new HashMap<>();
        loanDetails.put("amount", loanAmount);
        loanDetails.put("term", selectedTerm);
        loanDetails.put("interestRate", yearlyInterestRate);
        loanDetails.put("periodicPayment", periodicPayment);
        loanDetails.put("scheduleType", scheduleType);
        loanDetails.put("disbursementAccount", checkingAccount.getAccountNumber()); // Tài khoản nhận tiền

        // 2. Tạo đối tượng Request
        String requestId = UUID.randomUUID().toString();
        // Tạm thời lấy ID làm tên hiển thị cho nhân viên (có thể cải tiến lấy tên thật sau)
        String userName = "Khách hàng (UID: " + uid.substring(0, 5) + "...)";

        Request request = new Request(
                requestId,
                uid,
                userName,
                "LOAN_CREATE", // Loại yêu cầu: Đăng ký vay
                loanDetails    // Đính kèm cục dữ liệu vay
        );

        // 3. Gửi lên Firestore (Collection "requests")
        db.collection("requests").document(requestId).set(request)
                .addOnSuccessListener(aVoid -> {
                    // Hiển thị thông báo thành công & hướng dẫn
                    new AlertDialog.Builder(this)
                            .setTitle("Đã gửi hồ sơ vay")
                            .setMessage("Yêu cầu vay vốn của bạn đã được gửi lên hệ thống.\n\n" +
                                    "Nhân viên ngân hàng sẽ xét duyệt hồ sơ dựa trên thu nhập và lịch sử tín dụng của bạn.\n\n" +
                                    "Vui lòng chờ thông báo kết quả.")
                            .setPositiveButton("Đã hiểu", (dialog, which) -> finish()) // Đóng màn hình khi bấm OK
                            .setCancelable(false)
                            .show();
                })
                .addOnFailureListener(e -> {
                    btnConfirm.setEnabled(true);
                    btnConfirm.setText("XÁC NHẬN ĐĂNG KÝ");
                    Toast.makeText(this, "Lỗi gửi hồ sơ: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}