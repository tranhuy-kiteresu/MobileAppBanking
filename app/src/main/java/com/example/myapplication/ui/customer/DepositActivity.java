package com.example.myapplication.ui.customer;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.utils.VnPayHelper;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class DepositActivity extends AppCompatActivity {

    private EditText etDepositAmount;
    private Button btnConfirmDeposit;
    private Spinner spnPaymentMethod; // [MỚI] Khai báo Spinner

    private FirebaseFirestore db;
    private String myUid;
    private String myAccountNumber;
    private double currentDepositAmount = 0;

    // Biến lưu phương thức đang chọn
    private String selectedMethod = "VNPAY";

    // Launcher nhận kết quả từ màn hình Web thanh toán
    ActivityResultLauncher<Intent> paymentLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String status = result.getData().getStringExtra("RESULT");
                    if ("SUCCESS".equals(status)) {
                        processDepositToFirebase(currentDepositAmount);
                    } else {
                        Toast.makeText(this, "Giao dịch không thành công hoặc bị hủy", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_deposit);

        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            myUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
            loadMyAccountNumber();
        } else {
            Toast.makeText(this, "Vui lòng đăng nhập lại!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        setupSpinner(); // [MỚI] Cài đặt dữ liệu cho Spinner
        setupEvents();
    }

    private void initViews() {
        etDepositAmount = findViewById(R.id.etDepositAmount);
        btnConfirmDeposit = findViewById(R.id.btnConfirmDeposit);
        spnPaymentMethod = findViewById(R.id.spnPaymentMethod);
    }

    // [MỚI] Hàm cài đặt Spinner
    private void setupSpinner() {
        ArrayList<String> methods = new ArrayList<>();
        methods.add("Cổng thanh toán VNPAY-QR");
        methods.add("Thẻ Visa / MasterCard (Stripe)"); // Để sẵn cho tương lai
        // methods.add("Ví MoMo");

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, methods);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spnPaymentMethod.setAdapter(adapter);

        // Bắt sự kiện khi chọn item trong Spinner
        spnPaymentMethod.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 0) {
                    selectedMethod = "VNPAY";
                    btnConfirmDeposit.setText("THANH TOÁN QUA VNPAY");
                    btnConfirmDeposit.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(android.R.color.holo_blue_dark)));
                } else if (position == 1) {
                    selectedMethod = "STRIPE";
                    btnConfirmDeposit.setText("THANH TOÁN QUA STRIPE");
                    btnConfirmDeposit.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(android.R.color.holo_purple)));
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                selectedMethod = "VNPAY";
            }
        });
    }

    private void setupEvents() {
        btnConfirmDeposit.setOnClickListener(v -> handleDepositClick());
    }

    private void handleDepositClick() {
        String amountStr = etDepositAmount.getText().toString().trim();
        if (amountStr.isEmpty()) {
            etDepositAmount.setError("Vui lòng nhập số tiền");
            return;
        }

        currentDepositAmount = Double.parseDouble(amountStr);

        if (currentDepositAmount < 10000) {
            etDepositAmount.setError("Số tiền nạp tối thiểu 10.000 VND");
            return;
        }

        if (myAccountNumber == null) {
            Toast.makeText(this, "Đang tải thông tin tài khoản, vui lòng đợi...", Toast.LENGTH_SHORT).show();
            loadMyAccountNumber();
            return;
        }

        // Kiểm tra phương thức thanh toán
        if ("VNPAY".equals(selectedMethod)) {
            processVnPayPayment();
        } else if ("STRIPE".equals(selectedMethod)) {
            Toast.makeText(this, "Tính năng Stripe đang bảo trì. Vui lòng dùng VNPAY.", Toast.LENGTH_SHORT).show();
            // Sau này bạn code logic Stripe ở đây
        }
    }

    private void processVnPayPayment() {
        try {
            String paymentUrl = VnPayHelper.createPaymentUrl(
                    String.valueOf((int) currentDepositAmount),
                    "Nap tien vao Nova Bank"
            );

            Intent intent = new Intent(DepositActivity.this, PaymentWebViewActivity.class);
            intent.putExtra("PAYMENT_URL", paymentUrl);
            paymentLauncher.launch(intent);

        } catch (Exception e) {
            Toast.makeText(this, "Lỗi tạo URL VNPAY: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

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

    // --- XỬ LÝ CỘNG TIỀN VÀO FIREBASE SAU KHI THANH TOÁN THÀNH CÔNG ---

    private void processDepositToFirebase(double amount) {
        btnConfirmDeposit.setEnabled(false);
        btnConfirmDeposit.setText("Đang xử lý cộng tiền...");

        final DocumentReference accountRef = db.collection("accounts").document(myAccountNumber);

        db.runTransaction(transaction -> {
            Account account = transaction.get(accountRef).toObject(Account.class);
            if (account == null) {
                throw new FirebaseFirestoreException("Không tìm thấy tài khoản", FirebaseFirestoreException.Code.ABORTED);
            }

            double newBalance = account.getBalance() + amount;
            transaction.update(accountRef, "balance", newBalance);
            String desc = "NAP TIEN TAI KHOAN - KENH " + selectedMethod + " - GD " + System.currentTimeMillis();

            DocumentReference newTransRef = db.collection("transactions").document();
            String transId = newTransRef.getId();
            Map<String, Object> transData = new HashMap<>();

            transData.put("transactionId", transId);
            transData.put("senderId", "GATEWAY_" + selectedMethod); // Lưu rõ nguồn nạp
            transData.put("receiverId", myUid);
            transData.put("sourceAccount", selectedMethod);
            transData.put("receiverAccount", myAccountNumber);
            transData.put("receiverName", "TK CHINH (" + myAccountNumber + ")");
            transData.put("amount", amount);
            transData.put("content", desc);
            transData.put("bankName", selectedMethod + " Gateway");
            transData.put("timestamp", new Timestamp(new Date()));
            transData.put("type", "deposit");

            transaction.set(newTransRef, transData);
            return null;
        }).addOnSuccessListener(o -> {
            // MỞ MÀN HÌNH HÓA ĐƠN
            Intent intent = new Intent(DepositActivity.this, InvoiceActivity.class);
            intent.putExtra("AMOUNT", amount);
            intent.putExtra("SOURCE", "Cổng thanh toán " + selectedMethod);
            intent.putExtra("RECEIVER", "Tài khoản của bạn (" + myAccountNumber + ")");
            intent.putExtra("CONTENT", "Nạp tiền online thành công");
            intent.putExtra("TIME", System.currentTimeMillis());
            intent.putExtra("TRANS_ID", "TRX_DEP_" + System.currentTimeMillis());

            startActivity(intent);
            finish(); // Đóng màn hình nạp tiền
        }).addOnFailureListener(e -> {
            Toast.makeText(this, "Lỗi hệ thống: " + e.getMessage(), Toast.LENGTH_LONG).show();
            btnConfirmDeposit.setEnabled(true);
            btnConfirmDeposit.setText("THỬ LẠI");
        });
    }
}