package com.example.myapplication.ui.customer;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.utils.VnPayHelper; // <-- Đã import đúng từ utils
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class DepositActivity extends AppCompatActivity {

    private EditText etDepositAmount;
    private Button btnConfirmDeposit;

    private FirebaseFirestore db;
    private String myUid;
    private String myAccountNumber; // Số tài khoản chính để nạp tiền vào
    private double currentDepositAmount = 0; // Biến tạm lưu số tiền đang nạp

    // Launcher để nhận kết quả từ PaymentWebViewActivity
    ActivityResultLauncher<Intent> paymentLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String status = result.getData().getStringExtra("RESULT");
                    if ("SUCCESS".equals(status)) {
                        // Thanh toán VNPay thành công -> Tiến hành cộng tiền vào Firebase
                        processDepositToFirebase(currentDepositAmount);
                    } else {
                        Toast.makeText(this, "Giao dịch không thành công", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_deposit);

        // 1. Khởi tạo Firebase
        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            myUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
            loadMyAccountNumber(); // Tải số tài khoản Checking
        } else {
            Toast.makeText(this, "Vui lòng đăng nhập lại!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // 2. Ánh xạ View
        etDepositAmount = findViewById(R.id.etDepositAmount);
        btnConfirmDeposit = findViewById(R.id.btnConfirmDeposit);

        // Cập nhật giao diện nút bấm cho VNPay
        btnConfirmDeposit.setText("THANH TOÁN QUA VNPAY");
        btnConfirmDeposit.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(android.R.color.holo_blue_dark)));

        // 3. Xử lý sự kiện Click
        btnConfirmDeposit.setOnClickListener(v -> handleDepositClick());
    }

    private void handleDepositClick() {
        String amountStr = etDepositAmount.getText().toString().trim();
        if (amountStr.isEmpty()) {
            etDepositAmount.setError("Vui lòng nhập số tiền");
            return;
        }

        currentDepositAmount = Double.parseDouble(amountStr);

        // VNPay yêu cầu số tiền tối thiểu (thường là 10.000 VND hoặc 5.000 VND tùy config)
        if (currentDepositAmount < 10000) {
            etDepositAmount.setError("Số tiền nạp tối thiểu 10.000 VND");
            return;
        }

        if (myAccountNumber == null) {
            Toast.makeText(this, "Đang tải thông tin tài khoản, vui lòng đợi...", Toast.LENGTH_SHORT).show();
            loadMyAccountNumber(); // Thử tải lại
            return;
        }

        // Tạo URL thanh toán và mở WebView
        try {
            // Gọi Helper từ package utils để tạo URL
            String paymentUrl = VnPayHelper.createPaymentUrl(
                    String.valueOf((int) currentDepositAmount),
                    "Nap tien vao Nova Bank" // Nội dung hiển thị trên cổng thanh toán
            );

            // Chuyển sang màn hình WebView để người dùng nhập thẻ
            Intent intent = new Intent(DepositActivity.this, PaymentWebViewActivity.class);
            intent.putExtra("PAYMENT_URL", paymentUrl);
            paymentLauncher.launch(intent);

        } catch (Exception e) {
            Toast.makeText(this, "Lỗi tạo URL: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    // Hàm lấy số tài khoản Checking của bản thân từ Firestore
    private void loadMyAccountNumber() {
        db.collection("accounts")
                .whereEqualTo("ownerId", myUid)
                .whereEqualTo("type", "checking")
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        Account acc = snapshots.getDocuments().get(0).toObject(Account.class);
                        if (acc != null) {
                            myAccountNumber = acc.getAccountNumber();
                        }
                    } else {
                        Toast.makeText(this, "Không tìm thấy tài khoản Checking!", Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi tải tài khoản: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    // Hàm cộng tiền vào Firestore sau khi VNPay trả về Success
    private void processDepositToFirebase(double amount) {
        btnConfirmDeposit.setEnabled(false);
        btnConfirmDeposit.setText("Đang xử lý cộng tiền...");

        final DocumentReference accountRef = db.collection("accounts").document(myAccountNumber);

        db.runTransaction(transaction -> {
            Account account = transaction.get(accountRef).toObject(Account.class);
            if (account == null) {
                throw new FirebaseFirestoreException("Không tìm thấy tài khoản", FirebaseFirestoreException.Code.ABORTED);
            }

            // 1. Cộng tiền vào số dư
            double newBalance = account.getBalance() + amount;
            transaction.update(accountRef, "balance", newBalance);

            // 2. Ghi lịch sử giao dịch (Transaction)
            DocumentReference newTransRef = db.collection("transactions").document();
            Map<String, Object> transData = new HashMap<>();
            transData.put("senderId", "VNPAY_GATEWAY"); // Người gửi là hệ thống
            transData.put("receiverId", myUid);
            transData.put("sourceAccount", "VNPAY");
            transData.put("receiverAccount", myAccountNumber);
            transData.put("receiverName", "Bạn");
            transData.put("amount", amount);
            transData.put("content", "Nạp tiền online");
            transData.put("bankName", "VNPay Gateway"); // <-- Ghi rõ nguồn tiền
            transData.put("timestamp", new Timestamp(new Date()));
            transData.put("type", "deposit"); // Loại giao dịch nạp tiền

            transaction.set(newTransRef, transData);
            return null;
        }).addOnSuccessListener(o -> {
            Toast.makeText(this, "Nạp tiền thành công!", Toast.LENGTH_LONG).show();
            finish(); // Đóng màn hình nạp tiền
        }).addOnFailureListener(e -> {
            Toast.makeText(this, "Lỗi hệ thống: " + e.getMessage(), Toast.LENGTH_LONG).show();
            btnConfirmDeposit.setEnabled(true);
            btnConfirmDeposit.setText("THANH TOÁN QUA VNPAY");
        });
    }
}