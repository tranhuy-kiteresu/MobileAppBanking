package com.example.myapplication.ui.customer;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

// [ĐÃ SỬA] Import đúng package mà bạn đã đặt file Dialog
import com.example.myapplication.ui.customer.PinConfirmDialog;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog; // Vẫn giữ cái này cho OTP Dialog
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.auth.FaceAuthActivity;
import com.example.myapplication.utils.MoneyUtils;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

// Implement Interface để nhận kết quả từ Dialog PIN
public class TransferActivity extends AppCompatActivity implements PinConfirmDialog.OnPinListener {

    // --- Khai báo View ---
    private LinearLayout layoutStep1, layoutStep2;

    // Step 1 Views
    private TextView tvSourceAccount, tvReceiverName, btnCheckUser;
    private EditText etReceiverAccount, etAmount, etContent;
    private Button btnGoToReview;
    private ImageButton btnScanReceiverQr;
    private Spinner spnBank;
    private ImageView btnBackHeader;

    // Step 2 Views (Review)
    private TextView tvRevSource, tvRevDest, tvRevName, tvRevBank, tvRevAmount, tvRevContent;
    private Button btnBackToStep1, btnConfirmTransfer;

    // --- Firebase & Data ---
    private FirebaseFirestore db;
    private String myAccountNumber, myUid;
    private double myBalance;
    private String receiverUid, receiverName;
    private User myUserProfile;

    // --- Biến trạng thái ---
    private boolean isInternalTransfer = true;
    private String selectedBankName = "NOVA BANK";
    private String myRealPin = null;

    // --- Cấu hình Logic ---
    private CountDownTimer otpTimer;
    private static final double HIGH_VALUE_THRESHOLD = 10000000;

    // Launcher
    private final ActivityResultLauncher<Intent> scanQrLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String scannedAccount = result.getData().getStringExtra("SCANNED_ACCOUNT");
                    if (scannedAccount != null) {
                        etReceiverAccount.setText(scannedAccount);
                        if (isInternalTransfer) btnCheckUser.performClick();
                    }
                }
            }
    );

    private final ActivityResultLauncher<Intent> faceAuthLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) showLiveDigitalOtpDialog();
                else Toast.makeText(this, "Xác thực thất bại", Toast.LENGTH_SHORT).show();
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transfer);

        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            myUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            finish();
            return;
        }

        initViews();
        setupBankSpinner();
        loadMyAccountInfo();
        loadMyUserProfile();

        // Xử lý Intent điền sẵn (từ danh bạ/quét mã ngoài)
        String preFilledAccount = getIntent().getStringExtra("PRE_FILLED_ACCOUNT");
        if (preFilledAccount != null && !preFilledAccount.isEmpty()) {
            etReceiverAccount.setText(preFilledAccount);
            etReceiverAccount.postDelayed(() -> {
                if (isInternalTransfer) btnCheckUser.performClick();
            }, 500);
        }

        // --- CÁC SỰ KIỆN CLICK ---
        btnBackHeader.setOnClickListener(v -> finish());
        btnCheckUser.setOnClickListener(v -> checkReceiver());

        // 1. Chuyển từ Step 1 -> Step 2
        btnGoToReview.setOnClickListener(v -> validateAndShowReview());

        // 2. Quay lại Step 1
        btnBackToStep1.setOnClickListener(v -> {
            layoutStep2.setVisibility(View.GONE);
            layoutStep1.setVisibility(View.VISIBLE);
        });

        // 3. Xác nhận chuyển (Ở Step 2)
        btnConfirmTransfer.setOnClickListener(v -> initiateTransferAuth());

        btnScanReceiverQr.setOnClickListener(v -> {
            if (isInternalTransfer) {
                Intent intent = new Intent(TransferActivity.this, ScanTransferActivity.class);
                scanQrLauncher.launch(intent);
            } else {
                Toast.makeText(this, "Chỉ hỗ trợ quét QR nội bộ", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void initViews() {
        // Step 1
        layoutStep1 = findViewById(R.id.layoutStep1_Input);
        tvSourceAccount = findViewById(R.id.tvSourceAccount);
        tvReceiverName = findViewById(R.id.tvReceiverName);
        etReceiverAccount = findViewById(R.id.etReceiverAccount);
        etAmount = findViewById(R.id.etAmount);
        etContent = findViewById(R.id.etContent);
        btnCheckUser = findViewById(R.id.btnCheckUser);
        btnGoToReview = findViewById(R.id.btnGoToReview);
        btnScanReceiverQr = findViewById(R.id.btnScanReceiverQr);
        spnBank = findViewById(R.id.spnBank);
        btnBackHeader = findViewById(R.id.btnBackHeader);

        // Step 2
        layoutStep2 = findViewById(R.id.layoutStep2_Review);
        tvRevSource = findViewById(R.id.tvRevSource);
        tvRevDest = findViewById(R.id.tvRevDest);
        tvRevName = findViewById(R.id.tvRevName);
        tvRevBank = findViewById(R.id.tvRevBank);
        tvRevAmount = findViewById(R.id.tvRevAmount);
        tvRevContent = findViewById(R.id.tvRevContent);
        btnBackToStep1 = findViewById(R.id.btnBackToStep1);
        btnConfirmTransfer = findViewById(R.id.btnConfirmTransfer);
    }

    private void setupBankSpinner() {
        String[] banks = {"NOVA BANK (Nội bộ)", "Vietcombank", "Techcombank", "MB Bank", "ACB", "BIDV"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, banks);
        spnBank.setAdapter(adapter);

        spnBank.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedBankName = banks[position];
                if (position == 0) {
                    isInternalTransfer = true;
                    tvReceiverName.setText("");
                    btnCheckUser.setVisibility(View.VISIBLE);
                    btnScanReceiverQr.setVisibility(View.VISIBLE);
                    etReceiverAccount.setHint("Nhập STK");
                } else {
                    isInternalTransfer = false;
                    tvReceiverName.setText("Chuyển liên ngân hàng");
                    btnCheckUser.setVisibility(View.GONE);
                    btnScanReceiverQr.setVisibility(View.GONE);
                    etReceiverAccount.setHint("Nhập STK Ngân hàng bạn");
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void loadMyUserProfile() {
        db.collection("users").document(myUid).get().addOnSuccessListener(ds -> {
            if (ds.exists()) {
                myUserProfile = ds.toObject(User.class);
                if (myUserProfile != null) myRealPin = myUserProfile.getPin();
            }
        });
    }

    private void loadMyAccountInfo() {
        db.collection("accounts").whereEqualTo("ownerId", myUid).whereEqualTo("type", "checking").get().addOnSuccessListener(ss -> {
            if (!ss.isEmpty()) {
                Account acc = ss.getDocuments().get(0).toObject(Account.class);
                if (acc != null) {
                    myAccountNumber = acc.getAccountNumber();
                    myBalance = acc.getBalance();
                    tvSourceAccount.setText(String.format("%s\n(SD: %,.0f đ)", myAccountNumber, myBalance));
                }
            }
        });
    }

    private void checkReceiver() {
        if (!isInternalTransfer) return;
        String accNum = etReceiverAccount.getText().toString().trim();
        if (accNum.isEmpty()) { etReceiverAccount.setError("Nhập STK"); return; }
        if (accNum.equals(myAccountNumber)) { etReceiverAccount.setError("Trùng STK nguồn"); return; }

        db.collection("accounts").document(accNum).get().addOnSuccessListener(ds -> {
            if (ds.exists()) {
                Account acc = ds.toObject(Account.class);
                findReceiverName(acc.getOwnerId());
            } else {
                tvReceiverName.setText("Không tìm thấy tài khoản");
                tvReceiverName.setTextColor(Color.RED);
            }
        });
    }

    private void findReceiverName(String ownerId) {
        db.collection("users").document(ownerId).get().addOnSuccessListener(ds -> {
            if (ds.exists()) {
                User u = ds.toObject(User.class);
                receiverName = u.getFullName();
                receiverUid = u.getUid();
                tvReceiverName.setText(receiverName);
                tvReceiverName.setTextColor(Color.parseColor("#4CAF50"));
            }
        });
    }

    private void validateAndShowReview() {
        String amountStr = etAmount.getText().toString().trim();
        String recvAcc = etReceiverAccount.getText().toString().trim();

        if (recvAcc.isEmpty()) { etReceiverAccount.setError("Thiếu STK"); return; }
        if (amountStr.isEmpty()) { etAmount.setError("Nhập tiền"); return; }

        double amount = Double.parseDouble(amountStr);
        if (amount <= 0) { etAmount.setError("Số tiền sai"); return; }
        if (amount > myBalance) { Toast.makeText(this, "Số dư không đủ", Toast.LENGTH_SHORT).show(); return; }

        if (isInternalTransfer && receiverUid == null) {
            Toast.makeText(this, "Vui lòng bấm 'KIỂM TRA' trước!", Toast.LENGTH_SHORT).show();
            return;
        }

        // Đổ dữ liệu sang bảng Review
        tvRevSource.setText(myAccountNumber);
        tvRevDest.setText(recvAcc);
        tvRevName.setText(isInternalTransfer ? receiverName : "Người nhận ngoài");
        tvRevBank.setText(selectedBankName);
        tvRevAmount.setText(MoneyUtils.formatVND(amount));

        String content = etContent.getText().toString();
        tvRevContent.setText(content.isEmpty() ? "Chuyển tiền" : content);

        // Chuyển view
        layoutStep1.setVisibility(View.GONE);
        layoutStep2.setVisibility(View.VISIBLE);
    }

    private void initiateTransferAuth() {
        double amount = Double.parseDouble(etAmount.getText().toString());
        if (myUserProfile == null) {
            Toast.makeText(this, "Đang tải dữ liệu...", Toast.LENGTH_SHORT).show();
            loadMyUserProfile();
            return;
        }
        if (amount >= HIGH_VALUE_THRESHOLD) {
            openFaceAuthActivity();
        } else {
            showPinAuthDialog();
        }
    }

    private void openFaceAuthActivity() {
        if (myUserProfile.getFaceUrl() == null) {
            Toast.makeText(this, "Chưa có eKYC!", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, FaceAuthActivity.class);
        intent.putExtra("FACE_URL", myUserProfile.getFaceUrl());
        faceAuthLauncher.launch(intent);
    }

    // --- SỬ DỤNG CUSTOM PIN DIALOG MỚI ---
    private void showPinAuthDialog() {
        PinConfirmDialog dialog = new PinConfirmDialog();
        dialog.setListener(this); // Đăng ký nhận kết quả trả về
        dialog.show(getSupportFragmentManager(), "PinConfirmDialog");
    }

    // Nhận kết quả từ Dialog
    @Override
    public void onPinEntered(String pin) {
        if (pin.equals(myRealPin)) {
            // PIN đúng -> Chuyển sang bước OTP
            showLiveDigitalOtpDialog();
        } else {
            // PIN sai
            Toast.makeText(this, "Mã PIN không đúng!", Toast.LENGTH_SHORT).show();
        }
    }

    // --- OTP và Xử lý Giao dịch ---

    private void showLiveDigitalOtpDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Smart OTP - Bước cuối");
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(50, 40, 50, 10);
        final TextView tvOtp = new TextView(this);
        tvOtp.setTextSize(32);
        tvOtp.setTypeface(null, Typeface.BOLD);
        tvOtp.setTextColor(Color.BLUE);
        tvOtp.setGravity(Gravity.CENTER);
        layout.addView(tvOtp);
        final TextView tvTimer = new TextView(this);
        tvTimer.setGravity(Gravity.CENTER);
        layout.addView(tvTimer);
        builder.setView(layout);
        builder.setPositiveButton("XÁC NHẬN CHUYỂN", (d, w) -> {
            stopTimer();
            processTransaction();
        });
        builder.setNegativeButton("Hủy", (d, w) -> stopTimer());
        AlertDialog d = builder.create();
        d.setCanceledOnTouchOutside(false);
        d.show();
        startOtpCycle(tvOtp, tvTimer);
    }

    private void startOtpCycle(TextView tvOtp, TextView tvTimer) {
        String newOtp = String.format("%06d", new Random().nextInt(999999));
        tvOtp.setText(newOtp);
        if (otpTimer != null) otpTimer.cancel();
        otpTimer = new CountDownTimer(30000, 1000) {
            public void onTick(long m) { tvTimer.setText("Đổi sau: " + m / 1000 + "s"); }
            public void onFinish() { startOtpCycle(tvOtp, tvTimer); }
        }.start();
    }
    private void stopTimer() { if (otpTimer != null) otpTimer.cancel(); }

    private void processTransaction() {
        if (isInternalTransfer) performInternalTransaction();
        else performExternalTransaction();
    }

    private void performInternalTransaction() {
        final DocumentReference senderRef = db.collection("accounts").document(myAccountNumber);
        final DocumentReference receiverRef = db.collection("accounts").document(etReceiverAccount.getText().toString());
        final double amount = Double.parseDouble(etAmount.getText().toString());
        final String content = etContent.getText().toString();

        db.runTransaction(transaction -> {
            Account sender = transaction.get(senderRef).toObject(Account.class);
            Account receiver = transaction.get(receiverRef).toObject(Account.class);
            if (sender == null || receiver == null) throw new FirebaseFirestoreException("Lỗi", FirebaseFirestoreException.Code.ABORTED);
            if (sender.getBalance() < amount) throw new FirebaseFirestoreException("Hết tiền", FirebaseFirestoreException.Code.ABORTED);

            transaction.update(senderRef, "balance", sender.getBalance() - amount);
            transaction.update(receiverRef, "balance", receiver.getBalance() + amount);

            // [EDIT START] Lấy ID thực tế từ Document Reference
            DocumentReference transRef = db.collection("transactions").document();
            String realTransId = transRef.getId(); // <--- LẤY ID TẠI ĐÂY
            // [EDIT END]

            Map<String, Object> data = new HashMap<>();
            data.put("transactionId", realTransId); // <--- THÊM FIELD NÀY VÀO DB
            data.put("senderId", myUid);
            data.put("receiverId", receiverUid);
            data.put("sourceAccount", myAccountNumber);
            data.put("receiverAccount", receiver.getAccountNumber());
            data.put("receiverName", receiverName);
            data.put("amount", amount);
            data.put("content", content);
            data.put("bankName", "NOVA BANK");
            data.put("timestamp", new Timestamp(new Date()));
            data.put("type", "transfer");
            transaction.set(transRef, data);

            return realTransId; // Trả về ID để dùng ở đoạn success (Optional, nhưng ở đây mình dùng biến local cũng được)
        }).addOnSuccessListener(realTransId -> { // Nhận ID từ return
            Intent intent = new Intent(this, InvoiceActivity.class);
            intent.putExtra("AMOUNT", amount);
            intent.putExtra("SOURCE", myAccountNumber);
            intent.putExtra("RECEIVER", receiverName + " (" + etReceiverAccount.getText().toString() + ")");
            intent.putExtra("CONTENT", content);
            intent.putExtra("TIME", System.currentTimeMillis());

            // [EDIT START] Dùng ID thực tế gửi sang hóa đơn
            intent.putExtra("TRANS_ID", (String) realTransId);
            // [EDIT END]

            startActivity(intent);
            finish();
        }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void performExternalTransaction() {
        final DocumentReference senderRef = db.collection("accounts").document(myAccountNumber);
        final double amount = Double.parseDouble(etAmount.getText().toString());
        final String content = etContent.getText().toString();
        final String targetAcc = etReceiverAccount.getText().toString();

        db.runTransaction(transaction -> {
            Account sender = transaction.get(senderRef).toObject(Account.class);
            if (sender == null) throw new FirebaseFirestoreException("Lỗi", FirebaseFirestoreException.Code.ABORTED);
            if (sender.getBalance() < amount) throw new FirebaseFirestoreException("Hết tiền", FirebaseFirestoreException.Code.ABORTED);

            transaction.update(senderRef, "balance", sender.getBalance() - amount);

            // [EDIT START] Lấy ID thực tế
            DocumentReference transRef = db.collection("transactions").document();
            String realTransId = transRef.getId(); // <--- LẤY ID TẠI ĐÂY
            // [EDIT END]

            Map<String, Object> data = new HashMap<>();
            data.put("transactionId", realTransId); // <--- THÊM FIELD NÀY
            data.put("senderId", myUid);
            data.put("receiverId", "EXTERNAL");
            data.put("sourceAccount", myAccountNumber);
            data.put("receiverAccount", targetAcc);
            data.put("receiverName", "Người dùng " + selectedBankName);
            data.put("amount", amount);
            data.put("content", content);
            data.put("bankName", selectedBankName);
            data.put("timestamp", new Timestamp(new Date()));
            data.put("type", "transfer_external");
            transaction.set(transRef, data);

            return realTransId; // Trả về ID
        }).addOnSuccessListener(realTransId -> {
            Intent intent = new Intent(this, InvoiceActivity.class);
            intent.putExtra("AMOUNT", amount);
            intent.putExtra("SOURCE", myAccountNumber);
            intent.putExtra("RECEIVER", targetAcc + " (" + selectedBankName + ")");
            intent.putExtra("CONTENT", content);
            intent.putExtra("TIME", System.currentTimeMillis());

            // [EDIT START] Dùng ID thực tế
            intent.putExtra("TRANS_ID", (String) realTransId);
            // [EDIT END]

            startActivity(intent);
            finish();
        }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}