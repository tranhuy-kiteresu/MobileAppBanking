package com.example.myapplication.ui.customer;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.adapter.AccountAdapter;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.auth.LoginActivity;
import com.example.myapplication.utils.MoneyUtils;
import com.example.myapplication.utils.NotificationHelper;
import com.example.myapplication.utils.QRGeneratorHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CustomerMainActivity extends AppCompatActivity {

    // View Components
    private TextView tvWelcome;
    private RecyclerView rvAccounts;

    // [FIX] Đổi từ Button sang View để tương thích với mọi loại thẻ trong XML (ImageView/LinearLayout/Button)
    private View btnLoan, btnOpenTransfer, btnHistory, btnDeposit, btnWithdraw, btnMyQr, btnScanQrMain, btnProfile, btnUtilities, btnSavings;

    private ImageButton btnLogout, btnToggleBalance,btnMap;
    private ProgressBar progressBar;

    // Logic Variables
    private String myPrimaryAccountNumber = null;
    private boolean isBalanceVisible = false;

    // Biến lưu số dư lần trước để so sánh (Key: AccountNumber, Value: Balance)
    private Map<String, Double> lastKnownBalances = new HashMap<>();
    private boolean isFirstLoad = true; // Cờ để tránh thông báo lúc vừa mở app

    // Firebase
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private AccountAdapter adapter;
    private List<Account> accountList;
    private ListenerRegistration accountListener;

    // Launcher
    private final ActivityResultLauncher<Intent> transferLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> { if (result.getResultCode() == RESULT_OK) Toast.makeText(this, "Giao dịch hoàn tất", Toast.LENGTH_SHORT).show(); }
    );

    private final ActivityResultLauncher<Intent> scanQrLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String scannedAccount = result.getData().getStringExtra("SCANNED_ACCOUNT");
                    if (scannedAccount != null) {
                        Intent intent = new Intent(CustomerMainActivity.this, TransferActivity.class);
                        intent.putExtra("PRE_FILLED_ACCOUNT", scannedAccount);
                        transferLauncher.launch(intent);
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_main);

        // Xin quyền Thông báo (Android 13+)
        askNotificationPermission();

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        accountList = new ArrayList<>();

        initViews();
        setupRecyclerView();
        setupClickListeners();

        // Load dữ liệu
        checkAndLoadUserProfile();
    }

    private void initViews() {
        tvWelcome = findViewById(R.id.tvWelcome);
        rvAccounts = findViewById(R.id.rvAccounts);
        progressBar = findViewById(R.id.progressBar);
        btnLogout = findViewById(R.id.btnLogout);
        btnToggleBalance = findViewById(R.id.btnToggleBalance);
        btnMap = findViewById(R.id.btnMap);
        // Ánh xạ các nút chức năng (Giờ là View nên findViewById chạy tốt với cả ImageView lẫn Button)
        btnOpenTransfer = findViewById(R.id.btnOpenTransfer);
        btnScanQrMain = findViewById(R.id.btnScanQrMain);
        btnMyQr = findViewById(R.id.btnMyQr);
        btnHistory = findViewById(R.id.btnHistory);
        btnDeposit = findViewById(R.id.btnDeposit);
        btnWithdraw = findViewById(R.id.btnWithdraw);
        btnLoan = findViewById(R.id.btnLoan);
        btnProfile = findViewById(R.id.btnProfile);
        btnUtilities = findViewById(R.id.btnUtilities);
        btnSavings = findViewById(R.id.btnSavings);
    }

    private void setupRecyclerView() {
        rvAccounts.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AccountAdapter(accountList);
        rvAccounts.setAdapter(adapter);
        adapter.setShowBalance(false);
        updateEyeIcon();
    }

    private void setupClickListeners() {
        if (btnToggleBalance != null) {
            btnToggleBalance.setOnClickListener(v -> {
                isBalanceVisible = !isBalanceVisible;
                adapter.setShowBalance(isBalanceVisible);
                updateEyeIcon();
            });
        }
        // Thêm đoạn này vào
        if (btnMap != null) {
            btnMap.setOnClickListener(v -> {
                // Chuyển sang MapActivity (giả sử tên file của bạn là MapActivity)
                Intent intent = new Intent(CustomerMainActivity.this, MapActivity.class);
                startActivity(intent);
            });
        }
        // Kiểm tra null để tránh crash nếu layout XML chưa cập nhật kịp
        if (btnUtilities != null) {
            btnUtilities.setOnClickListener(v -> showUtilitiesMenu());
        }
        if (btnSavings != null) btnSavings.setOnClickListener(v -> startActivity(new Intent(this, SavingsActivity.class)));
        if (btnLoan != null) btnLoan.setOnClickListener(v -> startActivity(new Intent(this, LoanActivity.class)));
        if (btnDeposit != null) btnDeposit.setOnClickListener(v -> startActivity(new Intent(this, DepositActivity.class)));
        if (btnWithdraw != null) btnWithdraw.setOnClickListener(v -> startActivity(new Intent(this, WithdrawActivity.class)));

        if (btnScanQrMain != null) {
            btnScanQrMain.setOnClickListener(v -> {
                Intent intent = new Intent(this, ScanTransferActivity.class);
                scanQrLauncher.launch(intent);
            });
        }

        if (btnMyQr != null) btnMyQr.setOnClickListener(v -> showMyQrDialog());

        if (btnOpenTransfer != null) {
            btnOpenTransfer.setOnClickListener(v -> {
                Intent intent = new Intent(this, TransferActivity.class);
                transferLauncher.launch(intent);
            });
        }

        if (btnProfile != null) btnProfile.setOnClickListener(v -> startActivity(new Intent(this, UserProfileActivity.class)));
        if (btnHistory != null) btnHistory.setOnClickListener(v -> startActivity(new Intent(this, HistoryActivity.class)));

        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                mAuth.signOut();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            });
        }
    }

    private void updateEyeIcon() {
        if (btnToggleBalance == null) return;
        if (isBalanceVisible) {
            btnToggleBalance.setImageResource(android.R.drawable.ic_menu_view);
            btnToggleBalance.setAlpha(1.0f);
        } else {
            btnToggleBalance.setImageResource(android.R.drawable.ic_menu_view);
            btnToggleBalance.setAlpha(0.3f);
        }
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        startListeningToAccounts();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (accountListener != null) accountListener.remove();
        isFirstLoad = true;
        lastKnownBalances.clear();
    }

    private void startListeningToAccounts() {
        if (mAuth.getCurrentUser() == null) return;
        String uid = mAuth.getCurrentUser().getUid();

        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);

        accountListener = db.collection("accounts")
                .whereEqualTo("ownerId", uid)
                .addSnapshotListener((value, error) -> {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);

                    if (value != null) {
                        accountList.clear();
                        for (QueryDocumentSnapshot doc : value) {
                            Account acc = doc.toObject(Account.class);

                            if ("checking".equals(acc.getType())) {
                                accountList.add(acc);
                                myPrimaryAccountNumber = acc.getAccountNumber();
                                checkBalanceFluctuation(acc);
                            }
                        }
                        adapter.notifyDataSetChanged();
                        isFirstLoad = false;
                    }
                });
    }

    private void checkBalanceFluctuation(Account acc) {
        String accNum = acc.getAccountNumber();
        double newBalance = acc.getBalance();

        if (lastKnownBalances.containsKey(accNum)) {
            double oldBalance = lastKnownBalances.get(accNum);

            if (!isFirstLoad && oldBalance != newBalance) {
                double diff = newBalance - oldBalance;
                String title = "Biến động số dư";
                String msg;
                if (diff > 0) {
                    msg = "Tài khoản " + accNum + ": +" + MoneyUtils.formatVND(diff);
                } else {
                    msg = "Tài khoản " + accNum + ": " + MoneyUtils.formatVND(diff);
                }
                NotificationHelper.showBalanceNotification(this, title, msg);
            }
        }
        lastKnownBalances.put(accNum, newBalance);
    }

    private void checkAndLoadUserProfile() {
        if (mAuth.getCurrentUser() == null) return;
        String uid = mAuth.getCurrentUser().getUid();
        db.collection("users").document(uid).get().addOnSuccessListener(documentSnapshot -> {
            if (documentSnapshot.exists()) {
                User user = documentSnapshot.toObject(User.class);
                if (user != null) {
                    tvWelcome.setText("Xin chào, " + user.getFullName());
                    if (user.getPin() == null || user.getPin().isEmpty()) showCreatePinDialog(uid);
                }
            }
        });
    }

    private void showCreatePinDialog(String uid) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Thiết lập mã PIN giao dịch");
        builder.setMessage("Lần đầu đăng nhập, vui lòng tạo mã PIN 6 số.");
        builder.setCancelable(false);
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setMaxEms(6);
        builder.setView(input);
        builder.setPositiveButton("XÁC NHẬN", null);
        AlertDialog dialog = builder.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String newPin = input.getText().toString().trim();
            if (newPin.length() != 6) input.setError("Mã PIN phải đủ 6 số");
            else savePinToFirestore(uid, newPin, dialog);
        });
    }

    private void savePinToFirestore(String uid, String newPin, AlertDialog dialog) {
        db.collection("users").document(uid).update("pin", newPin)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Tạo PIN thành công!", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void showMyQrDialog() {
        if (myPrimaryAccountNumber == null) {
            Toast.makeText(this, "Đang tải thông tin tài khoản...", Toast.LENGTH_SHORT).show();
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_my_qr, null);
        builder.setView(view);
        AlertDialog dialog = builder.create();
        ImageView ivQr = view.findViewById(R.id.ivMyQrCode);
        TextView tvAccNum = view.findViewById(R.id.tvMyAccountNumberQr);
        Button btnClose = view.findViewById(R.id.btnCloseDialog);
        tvAccNum.setText("STK: " + myPrimaryAccountNumber);
        Bitmap qrBitmap = QRGeneratorHelper.generateQRCode(myPrimaryAccountNumber, 500, 500);
        if (qrBitmap != null) ivQr.setImageBitmap(qrBitmap);
        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    // [MỚI] Hàm hiển thị Menu Tiện ích
    private void showUtilitiesMenu() {
        // Danh sách các tùy chọn
        String[] options = {"Thanh toán hóa đơn (Điện/Nước/Internet)", "Nạp tiền điện thoại"};

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Chọn dịch vụ tiện ích");
        builder.setItems(options, (dialog, which) -> {
            if (which == 0) {
                // 1. Thanh toán hóa đơn (Code cũ)
                startActivity(new Intent(CustomerMainActivity.this, ServicePaymentActivity.class));
            } else if (which == 1) {
                // 2. Nạp tiền điện thoại (Sẽ làm ở bước tiếp theo)
                // Hiện tại cứ Toast thông báo trước, hoặc tạo sẵn Intent rỗng
                startActivity(new Intent(CustomerMainActivity.this, TopUpPhoneActivity.class));
                // Gợi ý: Bạn có thể tạo file TopUpPhoneActivity.java ngay bây giờ để tránh lỗi đỏ
                // Intent intent = new Intent(CustomerMainActivity.this, TopUpPhoneActivity.class);
                // startActivity(intent);
            }
        });
        builder.show();
    }
}