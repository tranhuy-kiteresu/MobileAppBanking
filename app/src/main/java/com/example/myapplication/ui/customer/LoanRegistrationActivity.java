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
import com.example.myapplication.model.Request;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.MoneyUtils;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class LoanRegistrationActivity extends AppCompatActivity {

    private EditText etLoanAmount;
    private RadioGroup rgLoanTerms, rgRepaymentSchedule;
    private RadioButton rb12, rb24, rb36, rbPayMonthly, rbPayBiWeekly;
    private TextView tvPaymentAmount, tvPaymentLabel, tvInterestInfo;
    private Button btnConfirm;

    private FirebaseFirestore db;
    private String uid;
    private Account checkingAccount;

    // Biến lưu thông tin định danh để gửi kèm Request (Tên + SĐT)
    private String currentUserName = "Khách hàng";
    private String currentUserPhone = "";

    // Biến lãi suất (Mặc định 12%, sẽ được cập nhật từ Server)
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

        // 1. Load thông tin User (Tên, SĐT) để chuẩn bị gửi Request
        loadUserInfo();

        // 2. Load lãi suất động từ hệ thống
        fetchLiveLoanRate();

        // 3. Load tài khoản thanh toán để giải ngân
        loadCheckingAccount();

        // Sự kiện nhập tiền -> Tính toán lại
        etLoanAmount.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { calculateRepayment(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        // Sự kiện thay đổi kỳ hạn hoặc lịch trả -> Tính toán lại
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

        // TextView hiển thị lãi suất (Nhớ thêm ID này trong XML nếu chưa có)
        tvInterestInfo = findViewById(R.id.tvInterestInfo);

        btnConfirm = findViewById(R.id.btnConfirmLoan);
    }

    // [HÀM MỚI] Lấy thông tin User để gửi kèm Request
    private void loadUserInfo() {
        db.collection("users").document(uid).get().addOnSuccessListener(doc -> {
            if (doc.exists()) {
                User u = doc.toObject(User.class);
                if (u != null) {
                    currentUserName = u.getFullName();
                    currentUserPhone = u.getPhoneNumber(); // Lưu SĐT thật vào biến
                }
            }
        });
    }

    // [HÀM QUAN TRỌNG] Tải lãi suất động từ Firestore (Khớp với Officer)
    private void fetchLiveLoanRate() {
        db.collection("system_config").document("loan_rates").get()
                .addOnSuccessListener(document -> {
                    if (document.exists() && document.contains("current_rate")) {
                        // Lấy giá trị từ DB (VD: 15.0)
                        double rateFromDb = document.getDouble("current_rate");

                        // Cập nhật biến lãi suất (Chia 100 để thành 0.15)
                        yearlyInterestRate = rateFromDb / 100.0;

                        // Hiển thị giao diện
                        if(tvInterestInfo != null)
                            tvInterestInfo.setText("Lãi suất hiện tại: " + rateFromDb + "%/năm");

                        // Tính lại tiền ngay lập tức
                        calculateRepayment();
                    } else {
                        if(tvInterestInfo != null)
                            tvInterestInfo.setText("Lãi suất mặc định: 12.0%/năm");
                    }
                })
                .addOnFailureListener(e -> {
                    if(tvInterestInfo != null)
                        tvInterestInfo.setText("Lỗi tải lãi suất (Dùng mặc định 12%)");
                });
    }

    private void loadCheckingAccount() {
        db.collection("accounts")
                .whereEqualTo("ownerId", uid)
                .whereEqualTo("type", "checking")
                .get().addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        checkingAccount = snapshots.getDocuments().get(0).toObject(Account.class);
                    }
                });
    }

    private void calculateRepayment() {
        String amountStr = etLoanAmount.getText().toString();
        if (amountStr.isEmpty()) {
            tvPaymentAmount.setText("0 đ");
            return;
        }

        try {
            double principal = Double.parseDouble(amountStr);
            int monthsTerm = 12; // Mặc định 12 tháng
            if (rb24.isChecked()) monthsTerm = 24;
            if (rb36.isChecked()) monthsTerm = 36;

            double periodicPayment = 0;
            if (rbPayMonthly.isChecked()) {
                tvPaymentLabel.setText("TRẢ HÀNG THÁNG");
                double monthlyRate = yearlyInterestRate / 12.0;
                // Công thức trả góp đều (PMT)
                periodicPayment = principal * (monthlyRate * Math.pow(1 + monthlyRate, monthsTerm))
                        / (Math.pow(1 + monthlyRate, monthsTerm) - 1);
            } else {
                tvPaymentLabel.setText("TRẢ MỖI 2 TUẦN");
                // 1 năm ~ 26 kỳ trả 2 tuần
                int biWeeklyPeriods = (int) ((monthsTerm / 12.0) * 26);
                double biWeeklyRate = yearlyInterestRate / 26.0;
                periodicPayment = principal * (biWeeklyRate * Math.pow(1 + biWeeklyRate, biWeeklyPeriods))
                        / (Math.pow(1 + biWeeklyRate, biWeeklyPeriods) - 1);
            }
            tvPaymentAmount.setText(MoneyUtils.formatVND(periodicPayment));
        } catch (Exception e) {
            tvPaymentAmount.setText("0 đ");
        }
    }

    private void handleLoanRegistration() {
        // Kiểm tra điều kiện
        if (checkingAccount == null) {
            Toast.makeText(this, "Cần có tài khoản thanh toán để giải ngân", Toast.LENGTH_SHORT).show();
            return;
        }
        String amountStr = etLoanAmount.getText().toString();
        if (amountStr.isEmpty()) return;

        double loanAmount = Double.parseDouble(amountStr);
        if (loanAmount < 1000000) {
            Toast.makeText(this, "Số tiền vay tối thiểu 1.000.000đ", Toast.LENGTH_SHORT).show();
            return;
        }

        int selectedTerm = 12;
        if (rb24.isChecked()) selectedTerm = 24;
        if (rb36.isChecked()) selectedTerm = 36;

        String scheduleType = rbPayMonthly.isChecked() ? "monthly_payment" : "bi_weekly_payment";

        // Lấy số tiền trả định kỳ từ text view (bỏ chữ đ)
        String payStr = tvPaymentAmount.getText().toString().replaceAll("[^\\d]", "");
        double periodicPayment = payStr.isEmpty() ? 0 : Double.parseDouble(payStr);

        btnConfirm.setEnabled(false);
        btnConfirm.setText("Đang gửi hồ sơ...");

        // 1. Đóng gói dữ liệu vay (Data Map)
        Map<String, Object> dataMap = new HashMap<>();
        dataMap.put("amount", loanAmount);
        dataMap.put("term", selectedTerm);
        dataMap.put("interestRate", yearlyInterestRate); // Lưu lại lãi suất tại thời điểm vay
        dataMap.put("scheduleType", scheduleType);
        dataMap.put("periodicPayment", periodicPayment);
        dataMap.put("disbursementAccount", checkingAccount.getAccountNumber());

        String requestId = UUID.randomUUID().toString();

        // 2. Tạo Request (Dùng Constructor MỚI có Tên và SĐT)
        Request request = new Request(
                requestId,
                uid,
                currentUserName,  // Gửi Tên thật
                currentUserPhone, // Gửi SĐT thật
                "LOAN_CREATE",
                dataMap           // Gửi kèm thông tin vay
        );

        // 3. Gửi lên Firestore
        db.collection("requests").document(requestId).set(request)
                .addOnSuccessListener(v -> {
                    new AlertDialog.Builder(this)
                            .setTitle("Thành công")
                            .setMessage("Hồ sơ vay đã được gửi lên hệ thống.\nLãi suất áp dụng: " + (yearlyInterestRate * 100) + "%/năm.")
                            .setPositiveButton("OK", (d, w) -> finish())
                            .setCancelable(false).show();
                })
                .addOnFailureListener(e -> {
                    btnConfirm.setEnabled(true);
                    btnConfirm.setText("XÁC NHẬN GIẢI NGÂN");
                    Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}