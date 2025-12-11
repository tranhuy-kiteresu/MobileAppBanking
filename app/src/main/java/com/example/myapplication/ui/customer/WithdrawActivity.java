package com.example.myapplication.ui.customer;

import android.Manifest;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.view.PreviewView;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.Atm;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.MoneyUtils;
import com.example.myapplication.utils.QRCodeScannerHelper;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class WithdrawActivity extends AppCompatActivity {

    // View cho Camera
    private CardView cameraContainer;
    private PreviewView previewView;
    private Button btnCloseCamera;

    // View nhập liệu cũ
    private EditText etAtmId, etAmount;
    private TextView tvBalanceInfo;
    private Button btnConfirmWithdraw;
    private ImageButton btnScanQr;

    // Firebase & Data
    private FirebaseFirestore db;
    private String myUid, myAccountNumber, myRealPin;
    private double myBalance;
    private CountDownTimer otpTimer;
    private static final double TRANSACTION_FEE = 1100;
    // Helper quét QR
    private QRCodeScannerHelper qrScannerHelper;

    // Launcher xin quyền Camera
    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    openCamera();
                } else {
                    Toast.makeText(this, "Cần quyền Camera để quét QR", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_withdraw);

        // 1. Khởi tạo Firebase
        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            myUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            finish();
            return;
        }

        // 2. Ánh xạ View
        initViews();

        // 3. Tải dữ liệu User (Số dư + PIN)
        loadMyData();

        // 4. Khởi tạo QR Scanner Helper
        qrScannerHelper = new QRCodeScannerHelper(this, this, previewView, new QRCodeScannerHelper.QRCodeResultListener() {
            @Override
            public void onQRCodeFound(String qrCode) {
                // Chạy trên UI Thread để cập nhật giao diện
                runOnUiThread(() -> {
                    // Gọi hàm kiểm tra mã QR trên Firebase ngay lập tức
                    verifyScannedQr(qrCode);
                });
            }

            @Override
            public void onScannerError(String error) {
                runOnUiThread(() -> Toast.makeText(WithdrawActivity.this, "Lỗi Camera: " + error, Toast.LENGTH_SHORT).show());
            }
        });

        // 5. Các sự kiện Click
        btnConfirmWithdraw.setOnClickListener(v -> validateAndSubmit());

        // Bấm nút Scan -> Check quyền -> Mở Camera
        btnScanQr.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                openCamera();
            } else {
                requestPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        // Nút đóng camera thủ công
        btnCloseCamera.setOnClickListener(v -> closeCamera());
    }

    private void initViews() {
        // Ánh xạ View Camera
        cameraContainer = findViewById(R.id.cameraContainer);
        previewView = findViewById(R.id.previewView);
        btnCloseCamera = findViewById(R.id.btnCloseCamera);

        // Ánh xạ View nhập liệu
        etAtmId = findViewById(R.id.etAtmId);
        etAmount = findViewById(R.id.etAmount);
        tvBalanceInfo = findViewById(R.id.tvBalanceInfo);
        btnConfirmWithdraw = findViewById(R.id.btnConfirmWithdraw);
        btnScanQr = findViewById(R.id.btnScanQr);
    }

    // --- LOGIC CAMERA ---

    private void openCamera() {
        cameraContainer.setVisibility(View.VISIBLE); // Hiện khung camera
        etAtmId.clearFocus(); // Ẩn bàn phím nếu đang hiện
        qrScannerHelper.startCamera(); // Bắt đầu quét
    }

    private void closeCamera() {
        cameraContainer.setVisibility(View.GONE); // Ẩn khung camera
        qrScannerHelper.stopCamera(); // Dừng quét
    }

    // Hàm kiểm tra mã QR sau khi quét
    private void verifyScannedQr(String scannedId) {
        // Tạm đóng camera để tránh quét liên tục
        qrScannerHelper.stopCamera();

        Toast.makeText(this, "Đang kiểm tra mã: " + scannedId, Toast.LENGTH_SHORT).show();

        db.collection("atms").document(scannedId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        // 1. MÃ ĐÚNG -> Có tồn tại trong Database
                        Atm atm = documentSnapshot.toObject(Atm.class);
                        if (atm != null) {
                            etAtmId.setText(atm.getId()); // Điền ID vào ô
                            closeCamera(); // Đóng giao diện camera

                            new AlertDialog.Builder(this)
                                    .setTitle("Đã tìm thấy ATM")
                                    .setMessage("Kết nối thành công tới: " + atm.getName())
                                    .setPositiveButton("OK", null)
                                    .show();
                        }
                    } else {
                        // 2. MÃ SAI -> Không tìm thấy trong Database
                        showInvalidQrDialog(scannedId);
                    }
                })
                .addOnFailureListener(e -> {
                    closeCamera();
                    Toast.makeText(this, "Lỗi kết nối: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void showInvalidQrDialog(String invalidCode) {
        closeCamera();

        new AlertDialog.Builder(this)
                .setTitle("Mã QR không hợp lệ")
                .setMessage("Mã \"" + invalidCode + "\" không tồn tại trong hệ thống.\nVui lòng quét lại.")
                .setPositiveButton("QUÉT LẠI", (dialog, which) -> openCamera())
                .setNegativeButton("ĐÓNG", null)
                .show();
    }

    // --- LOGIC LOAD DATA ---

    private void loadMyData() {
        // Lấy thông tin tài khoản Checking
        db.collection("accounts")
                .whereEqualTo("ownerId", myUid)
                .whereEqualTo("type", "checking")
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        Account acc = snapshots.getDocuments().get(0).toObject(Account.class);
                        if (acc != null) {
                            myAccountNumber = acc.getAccountNumber();
                            myBalance = acc.getBalance();
                            tvBalanceInfo.setText(String.format("Số dư khả dụng: %,.0f VND", myBalance));
                        }
                    }
                });

        // Lấy PIN của User
        db.collection("users").document(myUid).get().addOnSuccessListener(doc -> {
            User user = doc.toObject(User.class);
            if (user != null) myRealPin = user.getPin();
        });
    }

    // --- LOGIC VALIDATE & RÚT TIỀN ---

    private void validateAndSubmit() {
        String atmId = etAtmId.getText().toString().trim();
        String amountStr = etAmount.getText().toString().trim();

        if (atmId.isEmpty() || amountStr.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đủ thông tin", Toast.LENGTH_SHORT).show();
            return;
        }

        double amount = Double.parseDouble(amountStr);
        double totalDeduction = amount + TRANSACTION_FEE;
        if (amount < 50000) {
            etAmount.setError("Tối thiểu 50.000 VND"); return;
        }
        if (amount > myBalance) {
            Toast.makeText(this, "Số dư không đủ", Toast.LENGTH_SHORT).show(); return;
        }
        if (amount % 50000 != 0) {
            etAmount.setError("Số tiền phải là bội số của 50.000"); return;
        }
        if (totalDeduction > myBalance) {
            Toast.makeText(this, "Số dư không đủ để trả phí giao dịch (" + MoneyUtils.formatVND(TRANSACTION_FEE) + ")", Toast.LENGTH_LONG).show();
            return;
        }
        if (myRealPin == null) {
            Toast.makeText(this, "Đang tải dữ liệu bảo mật...", Toast.LENGTH_SHORT).show();
            loadMyData(); return;
        }

        // Kiểm tra trạng thái ATM lần cuối trước khi nhập PIN
        checkAtmAvailability(atmId, amount);
    }

    private void checkAtmAvailability(String atmId, double amount) {
        db.collection("atms").document(atmId).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        Atm atm = doc.toObject(Atm.class);
                        if (atm != null && "active".equals(atm.getStatus())) {
                            if (atm.getCurrentBalance() >= amount) {
                                // ATM ok -> Hiện Dialog nhập PIN
                                showPinAuthDialog(atmId, amount);
                            } else {
                                Toast.makeText(this, "Máy ATM tạm thời hết tiền mặt", Toast.LENGTH_LONG).show();
                            }
                        } else {
                            Toast.makeText(this, "Máy ATM đang bảo trì", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        etAtmId.setError("ID máy ATM không tồn tại");
                    }
                });
    }

    // --- SMART OTP (PIN + DIGITAL OTP) ---

    private void showPinAuthDialog(String atmId, double amount) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Xác thực rút tiền");
        builder.setMessage("Nhập mã PIN để xác nhận lệnh rút tiền.");
        builder.setCancelable(false);

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setMaxEms(6);
        builder.setView(input);

        builder.setPositiveButton("Xác nhận", null);
        builder.setNegativeButton("Hủy", (d, w) -> d.dismiss());

        AlertDialog dialog = builder.create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String inputPin = input.getText().toString().trim();
            if (inputPin.equals(myRealPin)) {
                dialog.dismiss();
                // PIN đúng -> Hiện Digital OTP
                showLiveDigitalOtpDialog(atmId, amount);
            } else {
                input.setError("Sai mã PIN!");
            }
        });
    }

    private void showLiveDigitalOtpDialog(String atmId, double amount) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Smart OTP - Rút tiền");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 20, 50, 10);
        layout.setGravity(Gravity.CENTER);
        TextView tvDetails = new TextView(this);
        tvDetails.setText(
                "Số tiền rút: " + String.format("%,.0f", amount) + " đ\n" +
                        "Phí giao dịch: " + String.format("%,.0f", TRANSACTION_FEE) + " đ\n" +
                        "Tổng trừ: " + String.format("%,.0f", (amount + TRANSACTION_FEE)) + " đ"
        );
        tvDetails.setTextSize(16);
        tvDetails.setTextColor(Color.BLACK);
        tvDetails.setGravity(Gravity.CENTER);
        tvDetails.setPadding(0, 0, 0, 30);
        layout.addView(tvDetails);
        // --------------------------
        final TextView tvOtp = new TextView(this);
        tvOtp.setTextSize(32);
        tvOtp.setTypeface(null, Typeface.BOLD);
        tvOtp.setTextColor(Color.parseColor("#F57C00"));
        tvOtp.setGravity(Gravity.CENTER);
        layout.addView(tvOtp);

        final TextView tvTimer = new TextView(this);
        tvTimer.setGravity(Gravity.CENTER);
        layout.addView(tvTimer);

        builder.setView(layout);
        builder.setPositiveButton("GỬI LỆNH ĐẾN ATM", (d, w) -> {
            stopTimer();
            processWithdrawal(atmId, amount);
        });
        builder.setNegativeButton("Hủy", (d, w) -> {
            stopTimer();
            d.dismiss();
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

    // --- TRANSACTION LOGIC ---

    private void processWithdrawal(String atmId, double amount) {
        Toast.makeText(this, "Đang xử lý...", Toast.LENGTH_SHORT).show();
        btnConfirmWithdraw.setEnabled(false);

        DocumentReference userAccRef = db.collection("accounts").document(myAccountNumber);
        DocumentReference atmRef = db.collection("atms").document(atmId);

        db.runTransaction(transaction -> {
            Account acc = transaction.get(userAccRef).toObject(Account.class);
            Atm atm = transaction.get(atmRef).toObject(Atm.class);

            if (acc == null || atm == null) throw new FirebaseFirestoreException("Lỗi dữ liệu", FirebaseFirestoreException.Code.ABORTED);

            // 1. TRỪ TIỀN USER (GỐC + PHÍ)
            double totalDeduction = amount + TRANSACTION_FEE;
            double newUserBalance = acc.getBalance() - totalDeduction;
            transaction.update(userAccRef, "balance", newUserBalance);

            // 2. TRỪ TIỀN TRONG MÁY ATM (CHỈ TRỪ GỐC)
            // Vì máy chỉ nhả ra tờ tiền, không nhả ra phí
            double newAtmBalance = atm.getCurrentBalance() - amount;
            transaction.update(atmRef, "currentBalance", newAtmBalance);

            // 3. LƯU LỊCH SỬ GIAO DỊCH
            DocumentReference newTransRef = db.collection("transactions").document();
            Map<String, Object> transData = new HashMap<>();
            transData.put("senderId", myUid);
            transData.put("receiverId", "ATM");
            transData.put("sourceAccount", myAccountNumber);
            transData.put("receiverAccount", atmId);
            transData.put("receiverName", atm.getName());

            // Lưu tổng tiền đã trừ (để hiển thị lịch sử cho đúng số dư biến động)
            transData.put("amount", totalDeduction);

            // Ghi chú rõ ràng
            transData.put("content", "Rút tiền ATM: " + String.format("%,.0f", amount) + " + Phí: " + String.format("%,.0f", TRANSACTION_FEE));

            transData.put("bankName", "NOVA BANK ATM");
            transData.put("timestamp", new Timestamp(new Date()));
            transData.put("type", "withdraw");

            transaction.set(newTransRef, transData);
            return null;
        }).addOnSuccessListener(o -> {
            new AlertDialog.Builder(this)
                    .setTitle("Giao dịch thành công")
                    .setMessage("Đã gửi lệnh thành công!\nATM " + atmId + " đang nhả tiền.\n\nĐã trừ: " + String.format("%,.0f", (amount + TRANSACTION_FEE)) + " VND")
                    .setPositiveButton("ĐÓNG", (d, w) -> finish())
                    .setCancelable(false)
                    .show();
        }).addOnFailureListener(e -> {
            Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            btnConfirmWithdraw.setEnabled(true);
        });
    }
}