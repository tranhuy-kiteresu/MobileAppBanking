package com.example.myapplication.ui.customer;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.auth.FaceAuthActivity; // Import Activity mới
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class TransferActivity extends AppCompatActivity {

    // --- Khai báo View ---
    private TextView tvSourceAccount, tvReceiverName;
    private EditText etReceiverAccount, etAmount, etContent;
    private Button btnCheckUser, btnConfirmTransfer;
    private ImageButton btnScanReceiverQr;
    private Spinner spnBank;

    // --- Firebase & Data ---
    private FirebaseFirestore db;
    private String myAccountNumber, myUid;
    private double myBalance;
    private String receiverUid, receiverName;
    private User myUserProfile; // Lưu thông tin user (để lấy faceUrl và PIN)

    // --- Biến trạng thái ---
    private boolean isInternalTransfer = true;
    private String selectedBankName = "NOVA BANK";
    private String myRealPin = null;

    // --- Cấu hình Logic ---
    private CountDownTimer otpTimer;
    private static final double HIGH_VALUE_THRESHOLD = 2000000; // Ngưỡng 2 triệu

    // =========================================================================
    //                        KHU VỰC XỬ LÝ KẾT QUẢ TRẢ VỀ
    // =========================================================================

    // 1. Nhận kết quả từ màn hình Quét QR (ScanTransferActivity)
    private final ActivityResultLauncher<Intent> scanQrLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String scannedAccount = result.getData().getStringExtra("SCANNED_ACCOUNT");
                    if (scannedAccount != null) {
                        etReceiverAccount.setText(scannedAccount);
                        // Nếu là nội bộ thì tự động bấm nút kiểm tra
                        if (isInternalTransfer) {
                            btnCheckUser.performClick();
                        }
                    }
                }
            }
    );

    // 2. Nhận kết quả từ màn hình Xác thực khuôn mặt (FaceAuthActivity) - QUAN TRỌNG
    private final ActivityResultLauncher<Intent> faceAuthLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    // FaceAuthActivity báo về là OK -> Chuyển sang bước OTP
                    showLiveDigitalOtpDialog();
                } else {
                    Toast.makeText(this, "Xác thực khuôn mặt thất bại hoặc bị hủy", Toast.LENGTH_SHORT).show();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transfer);

        // 1. Khởi tạo Firebase
        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            myUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            finish();
            return;
        }

        // 2. Khởi tạo View & Cài đặt
        initViews();
        setupBankSpinner();

        // 3. Tải dữ liệu
        loadMyAccountInfo();
        loadMyUserProfile();

        // 4. Xử lý Intent từ màn hình chính (nếu có quét QR trước)
        String preFilledAccount = getIntent().getStringExtra("PRE_FILLED_ACCOUNT");
        if (preFilledAccount != null && !preFilledAccount.isEmpty()) {
            etReceiverAccount.setText(preFilledAccount);
            // Delay xíu để UI kịp render nút check
            etReceiverAccount.postDelayed(() -> {
                if (btnCheckUser.getVisibility() == View.VISIBLE) {
                    btnCheckUser.performClick();
                }
            }, 500);
        }

        // 5. Sự kiện Click
        btnCheckUser.setOnClickListener(v -> checkReceiver());
        btnConfirmTransfer.setOnClickListener(v -> initiateTransferProcess());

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
        tvSourceAccount = findViewById(R.id.tvSourceAccount);
        tvReceiverName = findViewById(R.id.tvReceiverName);
        etReceiverAccount = findViewById(R.id.etReceiverAccount);
        etAmount = findViewById(R.id.etAmount);
        etContent = findViewById(R.id.etContent);
        btnCheckUser = findViewById(R.id.btnCheckUser);
        btnConfirmTransfer = findViewById(R.id.btnConfirmTransfer);
        btnScanReceiverQr = findViewById(R.id.btnScanReceiverQr);
        spnBank = findViewById(R.id.spnBank);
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
                    btnConfirmTransfer.setEnabled(false);
                    etReceiverAccount.setHint("Nhập số tài khoản nội bộ");
                } else {
                    isInternalTransfer = false;
                    tvReceiverName.setText("Chuyển liên ngân hàng");
                    btnCheckUser.setVisibility(View.GONE);
                    btnScanReceiverQr.setVisibility(View.GONE);
                    btnConfirmTransfer.setEnabled(true);
                    etReceiverAccount.setHint("Nhập số tài khoản ngân hàng bạn");
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    // --- TẢI DỮ LIỆU ---

    private void loadMyUserProfile() {
        db.collection("users").document(myUid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        myUserProfile = documentSnapshot.toObject(User.class);
                        if (myUserProfile != null) {
                            myRealPin = myUserProfile.getPin();
                        }
                    }
                });
    }

    private void loadMyAccountInfo() {
        db.collection("accounts")
                .whereEqualTo("ownerId", myUid)
                .whereEqualTo("type", "checking")
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        Account myAccount = snapshots.getDocuments().get(0).toObject(Account.class);
                        if (myAccount != null) {
                            myAccountNumber = myAccount.getAccountNumber();
                            myBalance = myAccount.getBalance();
                            tvSourceAccount.setText(String.format("Từ TK: %s (%,.0f đ)", myAccountNumber, myBalance));
                        }
                    } else {
                        tvSourceAccount.setText("Lỗi: Không tìm thấy tài khoản nguồn");
                        btnCheckUser.setEnabled(false);
                    }
                });
    }

    private void checkReceiver() {
        if (!isInternalTransfer) return;

        String receiverAccNum = etReceiverAccount.getText().toString().trim();
        if (receiverAccNum.isEmpty()) {
            etReceiverAccount.setError("Nhập STK");
            return;
        }
        if (receiverAccNum.equals(myAccountNumber)) {
            etReceiverAccount.setError("Trùng STK nguồn");
            return;
        }

        db.collection("accounts").document(receiverAccNum).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        Account receiverAcc = documentSnapshot.toObject(Account.class);
                        if (receiverAcc != null) {
                            findReceiverName(receiverAcc.getOwnerId());
                        }
                    } else {
                        tvReceiverName.setText("Tài khoản không tồn tại!");
                        tvReceiverName.setTextColor(Color.RED);
                        btnConfirmTransfer.setEnabled(false);
                    }
                });
    }

    private void findReceiverName(String ownerId) {
        db.collection("users").document(ownerId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        User receiver = documentSnapshot.toObject(User.class);
                        if (receiver != null) {
                            receiverName = receiver.getFullName();
                            tvReceiverName.setText("Người nhận: " + receiverName);
                            tvReceiverName.setTextColor(Color.parseColor("#4CAF50")); // Xanh lá
                            receiverUid = receiver.getUid();
                            btnConfirmTransfer.setEnabled(true);
                        }
                    }
                });
    }

    // =========================================================================
    //                        LOGIC ĐIỀU HƯỚNG XÁC THỰC
    // =========================================================================

    private void initiateTransferProcess() {
        // 1. Validate Input
        String amountStr = etAmount.getText().toString().trim();
        if (amountStr.isEmpty()) {
            etAmount.setError("Nhập số tiền");
            return;
        }

        double amount = Double.parseDouble(amountStr);
        if (amount > myBalance) {
            Toast.makeText(this, "Số dư không đủ!", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!isInternalTransfer && etReceiverAccount.getText().toString().isEmpty()) {
            etReceiverAccount.setError("Nhập số tài khoản");
            return;
        }

        // 2. Kiểm tra dữ liệu User đã tải xong chưa
        if (myUserProfile == null) {
            Toast.makeText(this, "Đang tải dữ liệu bảo mật...", Toast.LENGTH_SHORT).show();
            loadMyUserProfile();
            return;
        }

        // 3. QUYẾT ĐỊNH PHƯƠNG THỨC XÁC THỰC
        if (amount >= HIGH_VALUE_THRESHOLD) {
            // Trường hợp 1: >= 2 Triệu -> Gọi Activity FaceAuth
            openFaceAuthActivity();
        } else {
            // Trường hợp 2: < 2 Triệu -> Gọi Dialog PIN
            showPinAuthDialog();
        }
    }

    // --- HÀM GỌI SANG ACTIVITY MỚI ĐỂ TRÁNH CRASH ---
    private void openFaceAuthActivity() {
        // Kiểm tra xem User có ảnh Face chưa
        if (myUserProfile.getFaceUrl() == null || myUserProfile.getFaceUrl().isEmpty()) {
            Toast.makeText(this, "Bạn chưa đăng ký eKYC! Vui lòng cập nhật hồ sơ.", Toast.LENGTH_LONG).show();
            return;
        }

        // Tạo Intent gọi FaceAuthActivity
        Intent intent = new Intent(this, FaceAuthActivity.class);
        intent.putExtra("FACE_URL", myUserProfile.getFaceUrl()); // Truyền URL ảnh gốc qua để so sánh

        // Gọi bằng launcher
        faceAuthLauncher.launch(intent);
    }

    // --- HÀM XÁC THỰC PIN (CŨ) ---
    private void showPinAuthDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Xác thực PIN");
        builder.setMessage("Nhập mã PIN 6 số để tiếp tục.");
        builder.setCancelable(false);

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setMaxEms(6);
        builder.setView(input);

        builder.setPositiveButton("Xác nhận", null);
        builder.setNegativeButton("Hủy", (dialog, which) -> dialog.dismiss());

        AlertDialog dialog = builder.create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String inputPin = input.getText().toString().trim();
            if (myRealPin != null && inputPin.equals(myRealPin)) {
                dialog.dismiss();
                // PIN đúng -> Chuyển sang OTP
                showLiveDigitalOtpDialog();
            } else {
                input.setError("Sai mã PIN!");
            }
        });
    }

    // =========================================================================
    //                        LOGIC SMART OTP & GIAO DỊCH
    // =========================================================================

    private void showLiveDigitalOtpDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Smart OTP - Xác thực");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 10);
        layout.setGravity(Gravity.CENTER);

        final TextView tvOtp = new TextView(this);
        tvOtp.setTextSize(32);
        tvOtp.setTypeface(null, Typeface.BOLD);
        tvOtp.setTextColor(Color.parseColor("#1565C0"));
        tvOtp.setGravity(Gravity.CENTER);
        layout.addView(tvOtp);

        final TextView tvTimer = new TextView(this);
        tvTimer.setGravity(Gravity.CENTER);
        layout.addView(tvTimer);

        builder.setView(layout);

        builder.setPositiveButton("XÁC NHẬN CHUYỂN TIỀN", (dialog, which) -> {
            stopTimer();
            processTransaction();
        });

        builder.setNegativeButton("Hủy", (dialog, which) -> {
            stopTimer();
            dialog.dismiss();
        });

        AlertDialog dialog = builder.create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        dialog.setOnDismissListener(d -> stopTimer());

        startOtpCycle(tvOtp, tvTimer);
    }

    private void startOtpCycle(TextView tvOtp, TextView tvTimer) {
        String newOtp = String.format("%06d", new Random().nextInt(999999));
        tvOtp.setText(newOtp);

        if (otpTimer != null) otpTimer.cancel();
        otpTimer = new CountDownTimer(30000, 1000) {
            public void onTick(long millisUntilFinished) {
                tvTimer.setText("Mã đổi sau: " + millisUntilFinished / 1000 + "s");
            }

            public void onFinish() {
                startOtpCycle(tvOtp, tvTimer);
            }
        }.start();
    }

    private void stopTimer() {
        if (otpTimer != null) {
            otpTimer.cancel();
            otpTimer = null;
        }
    }

    private void processTransaction() {
        if (isInternalTransfer) {
            performInternalTransaction();
        } else {
            performExternalTransaction();
        }
    }

    private void performInternalTransaction() {
        final DocumentReference senderRef = db.collection("accounts").document(myAccountNumber);
        final DocumentReference receiverRef = db.collection("accounts").document(etReceiverAccount.getText().toString());
        final double amount = Double.parseDouble(etAmount.getText().toString());
        final String content = etContent.getText().toString();

        db.runTransaction(transaction -> {
            Account senderAcc = transaction.get(senderRef).toObject(Account.class);
            Account receiverAcc = transaction.get(receiverRef).toObject(Account.class);

            if (senderAcc == null || receiverAcc == null)
                throw new FirebaseFirestoreException("Lỗi Data", FirebaseFirestoreException.Code.ABORTED);
            if (senderAcc.getBalance() < amount)
                throw new FirebaseFirestoreException("Hết tiền", FirebaseFirestoreException.Code.ABORTED);

            transaction.update(senderRef, "balance", senderAcc.getBalance() - amount);
            transaction.update(receiverRef, "balance", receiverAcc.getBalance() + amount);

            DocumentReference newTransRef = db.collection("transactions").document();
            Map<String, Object> transData = new HashMap<>();
            transData.put("senderId", myUid);
            transData.put("receiverId", receiverUid);
            transData.put("sourceAccount", myAccountNumber);
            transData.put("receiverAccount", receiverAcc.getAccountNumber());
            transData.put("receiverName", receiverName);
            transData.put("amount", amount);
            transData.put("content", content);
            transData.put("bankName", "NOVA BANK");
            transData.put("timestamp", new Timestamp(new Date()));
            transData.put("type", "transfer");

            transaction.set(newTransRef, transData);
            return null;
        }).addOnSuccessListener(o -> {
            Toast.makeText(this, "Chuyển nội bộ thành công!", Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void performExternalTransaction() {
        final DocumentReference senderRef = db.collection("accounts").document(myAccountNumber);
        final double amount = Double.parseDouble(etAmount.getText().toString());
        final String content = etContent.getText().toString();
        final String targetAccount = etReceiverAccount.getText().toString();

        db.runTransaction(transaction -> {
            Account senderAcc = transaction.get(senderRef).toObject(Account.class);
            if (senderAcc == null)
                throw new FirebaseFirestoreException("Lỗi Data", FirebaseFirestoreException.Code.ABORTED);
            if (senderAcc.getBalance() < amount)
                throw new FirebaseFirestoreException("Hết tiền", FirebaseFirestoreException.Code.ABORTED);

            transaction.update(senderRef, "balance", senderAcc.getBalance() - amount);

            DocumentReference newTransRef = db.collection("transactions").document();
            Map<String, Object> transData = new HashMap<>();
            transData.put("senderId", myUid);
            transData.put("receiverId", "EXTERNAL");
            transData.put("sourceAccount", myAccountNumber);
            transData.put("receiverAccount", targetAccount);
            transData.put("receiverName", "Người dùng " + selectedBankName);
            transData.put("amount", amount);
            transData.put("content", content);
            transData.put("bankName", selectedBankName);
            transData.put("timestamp", new Timestamp(new Date()));
            transData.put("type", "transfer_external");

            transaction.set(newTransRef, transData);
            return null;
        }).addOnSuccessListener(o -> {
            Toast.makeText(this, "Chuyển liên ngân hàng thành công!", Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}