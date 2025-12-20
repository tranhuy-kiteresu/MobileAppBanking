package com.example.myapplication.ui.customer;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.Transaction;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.MoneyUtils;
import com.example.myapplication.utils.PhoneUtils; // Dùng lại Utils
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Date;
import java.util.Random;

public class TopUpPhoneActivity extends AppCompatActivity implements PinConfirmDialog.OnPinListener {

    private EditText etPhone;
    private TextView tvTotal;
    private Button btnConfirm;
    private ImageView btnBack;

    // Các nút chọn mệnh giá
    private Button btn10, btn20, btn50, btn100, btn200, btn500;
    private Button selectedButton = null; // Nút đang được chọn

    private double selectedAmount = 0;
    private Account sourceAccount;
    private FirebaseFirestore db;
    private String uid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_top_up_phone);

        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            finish(); return;
        }

        initViews();
        setupAmountButtons();

        // 1. Tự động điền SĐT của chính mình
        loadMyPhoneNumber();

        // 2. Tìm tài khoản thanh toán để trừ tiền
        loadSourceAccount();

        btnConfirm.setOnClickListener(v -> handleTopUpClick());
        btnBack.setOnClickListener(v -> finish());
    }

    private void initViews() {
        etPhone = findViewById(R.id.etPhoneNumber);
        tvTotal = findViewById(R.id.tvSelectedAmount);
        btnConfirm = findViewById(R.id.btnConfirmTopUp);
        btnBack = findViewById(R.id.btnBack);

        btn10 = findViewById(R.id.btn10k);
        btn20 = findViewById(R.id.btn20k);
        btn50 = findViewById(R.id.btn50k);
        btn100 = findViewById(R.id.btn100k);
        btn200 = findViewById(R.id.btn200k);
        btn500 = findViewById(R.id.btn500k);
    }

    // Thiết lập sự kiện click cho các nút tiền
    private void setupAmountButtons() {
        View.OnClickListener listener = v -> {
            Button clicked = (Button) v;
            double amount = 0;

            // Xác định số tiền dựa trên ID
            int id = clicked.getId();
            if (id == R.id.btn10k) amount = 10000;
            else if (id == R.id.btn20k) amount = 20000;
            else if (id == R.id.btn50k) amount = 50000;
            else if (id == R.id.btn100k) amount = 100000;
            else if (id == R.id.btn200k) amount = 200000;
            else if (id == R.id.btn500k) amount = 500000;

            selectAmount(amount, clicked);
        };

        btn10.setOnClickListener(listener);
        btn20.setOnClickListener(listener);
        btn50.setOnClickListener(listener);
        btn100.setOnClickListener(listener);
        btn200.setOnClickListener(listener);
        btn500.setOnClickListener(listener);
    }

    // Logic đổi màu nút khi chọn

    private void selectAmount(double amount, Button btn) {
        selectedAmount = amount;
        tvTotal.setText("Tổng tiền: " + MoneyUtils.formatVND(selectedAmount));

        // Reset màu nút cũ (nếu có)
        if (selectedButton != null) {
            selectedButton.setBackgroundColor(Color.TRANSPARENT);
            selectedButton.setTextColor(getColor(R.color.primary_blue)); // Màu xanh dương chủ đạo của bạn
        }

        // Set màu nút mới (Highlight)
        selectedButton = btn;
        selectedButton.setBackgroundColor(getColor(R.color.primary_blue)); // Màu nền khi chọn
        selectedButton.setTextColor(Color.WHITE);
    }

    private void loadMyPhoneNumber() {
        db.collection("users").document(uid).get().addOnSuccessListener(doc -> {
            if (doc.exists()) {
                User u = doc.toObject(User.class);
                if (u != null) etPhone.setText(u.getPhoneNumber());
            }
        });
    }

    private void loadSourceAccount() {
        db.collection("accounts")
                .whereEqualTo("ownerId", uid)
                .whereEqualTo("type", "checking")
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        sourceAccount = snapshots.getDocuments().get(0).toObject(Account.class);
                    }
                });
    }

    private void handleTopUpClick() {
        String phone = etPhone.getText().toString().trim();

        if (phone.isEmpty() || phone.length() < 9) {
            etPhone.setError("Số điện thoại không hợp lệ");
            return;
        }
        if (selectedAmount == 0) {
            Toast.makeText(this, "Vui lòng chọn mệnh giá", Toast.LENGTH_SHORT).show();
            return;
        }
        if (sourceAccount == null) {
            Toast.makeText(this, "Đang tải tài khoản, vui lòng thử lại...", Toast.LENGTH_SHORT).show();
            loadSourceAccount();
            return;
        }
        if (sourceAccount.getBalance() < selectedAmount) {
            Toast.makeText(this, "Số dư không đủ!", Toast.LENGTH_SHORT).show();
            return;
        }

        // Hiển thị Dialog nhập PIN
        PinConfirmDialog dialog = new PinConfirmDialog();
        dialog.setListener(this);
        dialog.show(getSupportFragmentManager(), "PinConfirm");
    }

    @Override
    public void onPinEntered(String pin) {
        // Kiểm tra PIN
        db.collection("users").document(uid).get().addOnSuccessListener(snapshot -> {
            String realPin = snapshot.getString("pin");
            if (realPin != null && realPin.equals(pin)) {
                performTransaction();
            } else {
                Toast.makeText(this, "Mã PIN không đúng!", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void performTransaction() {
        btnConfirm.setEnabled(false);
        btnConfirm.setText("Đang xử lý...");

        String transId = String.valueOf(System.currentTimeMillis());
        Timestamp now = Timestamp.now();
        String phone = etPhone.getText().toString();

        // Tạo Transaction Record
        Transaction transaction = new Transaction(
                transId,
                "TOPUP", // Loại giao dịch
                sourceAccount.getAccountNumber(),
                selectedAmount,
                "Nạp tiền ĐT: " + phone,
                now,
                "completed"
        );
        // Với Topup: Sender là mình, Receiver là nhà mạng (hoặc để trống)
        transaction.setReceiverName("VIETTEL/MOBI/VINA");
        transaction.setSenderId(uid);
        transaction.setReceiverId("PROVIDER_VIETTEL_MOBI_VINA"); // Giả lập

        db.runBatch(batch -> {
            // 1. Trừ tiền
            batch.update(db.collection("accounts").document(sourceAccount.getAccountNumber()),
                    "balance", sourceAccount.getBalance() - selectedAmount);

            // 2. Lưu lịch sử
            batch.set(db.collection("transactions").document(transId), transaction);

        }).addOnSuccessListener(aVoid -> {
            showSuccessDialog();
        }).addOnFailureListener(e -> {
            btnConfirm.setEnabled(true);
            btnConfirm.setText("NẠP NGAY");
            Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    private void showSuccessDialog() {
        new AlertDialog.Builder(this)
                .setTitle("NẠP TIỀN THÀNH CÔNG")
                .setMessage("Bạn đã nạp " + MoneyUtils.formatVND(selectedAmount) + " vào số điện thoại " + etPhone.getText().toString())
                .setPositiveButton("Về trang chủ", (d, w) -> {
                    // Reset về màn hình chính để refresh số dư
                    Intent intent = new Intent(this, CustomerMainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                    finish();
                })
                .setCancelable(false)
                .show();
    }
}