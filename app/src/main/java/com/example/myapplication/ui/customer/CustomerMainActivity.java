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
import com.example.myapplication.utils.NotificationHelper; // Import Helper mới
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

    // View
    private TextView tvWelcome;
    private RecyclerView rvAccounts;
    private Button btnLoan, btnOpenTransfer, btnHistory, btnDeposit, btnWithdraw, btnMyQr, btnScanQrMain, btnProfile, btnUtilities, btnSavings;
    private ImageButton btnLogout, btnToggleBalance;
    private ProgressBar progressBar;

    // Logic Variables
    private String myPrimaryAccountNumber = null;
    private boolean isBalanceVisible = false;

    // [MỚI] Biến lưu số dư lần trước để so sánh (Key: AccountNumber, Value: Balance)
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

        // [MỚI] Xin quyền Thông báo (Android 13+)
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

        if (btnUtilities != null) btnUtilities.setOnClickListener(v -> startActivity(new Intent(this, ServicePaymentActivity.class)));
        if (btnSavings != null) btnSavings.setOnClickListener(v -> startActivity(new Intent(this, SavingsActivity.class)));
        if (btnLoan != null) btnLoan.setOnClickListener(v -> startActivity(new Intent(this, LoanActivity.class)));
        if (btnDeposit != null) btnDeposit.setOnClickListener(v -> startActivity(new Intent(this, DepositActivity.class)));
        if (btnWithdraw != null) btnWithdraw.setOnClickListener(v -> startActivity(new Intent(this, WithdrawActivity.class)));

        btnScanQrMain.setOnClickListener(v -> {
            Intent intent = new Intent(this, ScanTransferActivity.class);
            scanQrLauncher.launch(intent);
        });
        btnMyQr.setOnClickListener(v -> showMyQrDialog());
        btnOpenTransfer.setOnClickListener(v -> {
            Intent intent = new Intent(this, TransferActivity.class);
            transferLauncher.launch(intent);
        });
        btnProfile.setOnClickListener(v -> startActivity(new Intent(this, UserProfileActivity.class)));
        btnHistory.setOnClickListener(v -> startActivity(new Intent(this, HistoryActivity.class)));
        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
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

    // --- [MỚI] HÀM XIN QUYỀN THÔNG BÁO ---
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
        // Reset cờ load lần đầu để khi mở lại app nó không báo loạn lên
        isFirstLoad = true;
        lastKnownBalances.clear();
    }

    // =============================================================
    // LOGIC: LẮNG NGHE TÀI KHOẢN + CHECK BIẾN ĐỘNG SỐ DƯ
    // =============================================================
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

                            // 1. Chỉ lấy tài khoản CHECKING hiển thị
                            if ("checking".equals(acc.getType())) {
                                accountList.add(acc);
                                myPrimaryAccountNumber = acc.getAccountNumber();

                                // --- [LOGIC MỚI] KIỂM TRA BIẾN ĐỘNG SỐ DƯ ---
                                checkBalanceFluctuation(acc);
                            }
                        }
                        adapter.notifyDataSetChanged();
                        isFirstLoad = false; // Đã xong lần load đầu tiên
                    }
                });
    }

    // Hàm so sánh và bắn thông báo
    private void checkBalanceFluctuation(Account acc) {
        String accNum = acc.getAccountNumber();
        double newBalance = acc.getBalance();

        // Nếu đã có dữ liệu cũ của tài khoản này
        if (lastKnownBalances.containsKey(accNum)) {
            double oldBalance = lastKnownBalances.get(accNum);

            // Nếu không phải lần load đầu tiên VÀ số dư có thay đổi
            if (!isFirstLoad && oldBalance != newBalance) {
                double diff = newBalance - oldBalance;

                String title = "Biến động số dư";
                String msg;
                if (diff > 0) {
                    msg = "Tài khoản " + accNum + ": +" + MoneyUtils.formatVND(diff);
                } else {
                    msg = "Tài khoản " + accNum + ": " + MoneyUtils.formatVND(diff);
                }

                // Gọi Helper bắn thông báo
                NotificationHelper.showBalanceNotification(this, title, msg);
            }
        }

        // Cập nhật lại số dư mới nhất vào map
        lastKnownBalances.put(accNum, newBalance);
    }

    // ... (Giữ nguyên phần User Profile & Pin Dialog cũ) ...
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
}