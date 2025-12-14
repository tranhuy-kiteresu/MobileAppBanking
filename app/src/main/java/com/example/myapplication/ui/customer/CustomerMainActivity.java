package com.example.myapplication.ui.customer;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.adapter.AccountAdapter;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.auth.LoginActivity;
import com.example.myapplication.utils.QRGeneratorHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class CustomerMainActivity extends AppCompatActivity {

    // Khai báo các View
    private TextView tvWelcome;
    private RecyclerView rvAccounts;
    private Button btnLoan, btnLogout, btnOpenTransfer, btnHistory, btnDeposit, btnWithdraw, btnMyQr, btnScanQrMain, btnProfile;

    // --- [THÊM MỚI] Khai báo nút Tiết kiệm ---
    private Button btnSavings;

    private ProgressBar progressBar;

    // Biến lưu số tài khoản chính (để tạo QR cá nhân)
    private String myPrimaryAccountNumber = null;

    // Firebase & Data
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private AccountAdapter adapter;
    private List<Account> accountList;
    private ListenerRegistration accountListener;

    // --- LAUNCHER 1: HỨNG KẾT QUẢ TỪ MÀN HÌNH CHUYỂN TIỀN ---
    private final ActivityResultLauncher<Intent> transferLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    Toast.makeText(this, "Giao dịch hoàn tất", Toast.LENGTH_SHORT).show();
                }
            }
    );

    // --- LAUNCHER 2: HỨNG KẾT QUẢ QUÉT QR TỪ MÀN HÌNH CHÍNH ---
    private final ActivityResultLauncher<Intent> scanQrLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    // Lấy kết quả quét được (Số tài khoản)
                    String scannedAccount = result.getData().getStringExtra("SCANNED_ACCOUNT");

                    if (scannedAccount != null) {
                        // Mở màn hình TransferActivity và truyền số tài khoản sang để điền sẵn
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

        // 1. Khởi tạo Firebase và List
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        accountList = new ArrayList<>();

        // 2. Ánh xạ View (Đảm bảo ID trong XML khớp với code này)
        tvWelcome = findViewById(R.id.tvWelcome);
        rvAccounts = findViewById(R.id.rvAccounts);

        btnLogout = findViewById(R.id.btnLogout);
        btnOpenTransfer = findViewById(R.id.btnOpenTransfer);
        btnScanQrMain = findViewById(R.id.btnScanQrMain); // Nút quét QR ngoài màn hình chính
        btnMyQr = findViewById(R.id.btnMyQr);             // Nút tạo QR cá nhân
        btnHistory = findViewById(R.id.btnHistory);
        btnDeposit = findViewById(R.id.btnDeposit);
        btnWithdraw = findViewById(R.id.btnWithdraw);
        btnLoan = findViewById(R.id.btnLoan);
        btnProfile = findViewById(R.id.btnProfile);

        // --- [THÊM MỚI] Ánh xạ nút Tiết kiệm ---
        btnSavings = findViewById(R.id.btnSavings);

        progressBar = findViewById(R.id.progressBar);

        // 3. Cài đặt RecyclerView
        rvAccounts.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AccountAdapter(accountList);
        rvAccounts.setAdapter(adapter);

        // 4. Tải thông tin User và kiểm tra PIN
        checkAndLoadUserProfile();

        // 5. Cài đặt sự kiện Click cho các nút

        // --- [THÊM MỚI] Sự kiện mở màn hình Tiết kiệm ---
        if (btnSavings != null) {
            btnSavings.setOnClickListener(v -> {
                Intent intent = new Intent(CustomerMainActivity.this, SavingsActivity.class);
                startActivity(intent);
            });
        }

        if (btnLoan != null) {
            btnLoan.setOnClickListener(v -> {
                Intent intent = new Intent(CustomerMainActivity.this, LoanActivity.class);
                startActivity(intent);
            });
        }


        // -> Nút Quét QR (Mới)
        btnScanQrMain.setOnClickListener(v -> {
            Intent intent = new Intent(this, ScanTransferActivity.class);
            scanQrLauncher.launch(intent);
        });

        // -> Nút Mã QR của tôi
        btnMyQr.setOnClickListener(v -> showMyQrDialog());

        // -> Nút Chuyển tiền
        btnOpenTransfer.setOnClickListener(v -> {
            Intent intent = new Intent(this, TransferActivity.class);
            transferLauncher.launch(intent);
        });

        // -> Nút Nạp tiền (Kiểm tra null phòng trường hợp chưa có trong layout cũ)
        if (btnDeposit != null) {
            btnDeposit.setOnClickListener(v -> startActivity(new Intent(this, DepositActivity.class)));
        }

        // -> Nút Rút tiền ATM
        if (btnWithdraw != null) {
            btnWithdraw.setOnClickListener(v -> startActivity(new Intent(this, WithdrawActivity.class)));
        }

        btnProfile.setOnClickListener(v -> {
            Intent intent = new Intent(CustomerMainActivity.this, UserProfileActivity.class);
            startActivity(intent);
        });

        // -> Nút Lịch sử
        btnHistory.setOnClickListener(v -> startActivity(new Intent(this, HistoryActivity.class)));

        // -> Nút Đăng xuất
        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Bắt đầu lắng nghe thay đổi tài khoản realtime
        startListeningToAccounts();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Dừng lắng nghe để tiết kiệm tài nguyên
        if (accountListener != null) accountListener.remove();
    }

    // =============================================================
    // KHU VỰC LOGIC: USER PROFILE & PIN (GIỮ NGUYÊN)
    // =============================================================

    private void checkAndLoadUserProfile() {
        if (mAuth.getCurrentUser() == null) return;
        String uid = mAuth.getCurrentUser().getUid();

        db.collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        User user = documentSnapshot.toObject(User.class);
                        if (user != null) {
                            tvWelcome.setText("Xin chào, " + user.getFullName());

                            // Kiểm tra: Nếu chưa có PIN -> Bắt buộc tạo ngay
                            if (user.getPin() == null || user.getPin().isEmpty()) {
                                showCreatePinDialog(uid);
                            }
                        }
                    }
                });
    }

    private void showCreatePinDialog(String uid) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Thiết lập mã PIN giao dịch");
        builder.setMessage("Lần đầu đăng nhập, vui lòng tạo mã PIN 6 số để bảo vệ tài sản.");
        builder.setCancelable(false); // Không cho tắt dialog

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setMaxEms(6);
        builder.setView(input);

        // Set null cho listener ở đây để override hành vi nút Positive sau (tránh auto close)
        builder.setPositiveButton("XÁC NHẬN", null);

        AlertDialog dialog = builder.create();
        dialog.show();

        // Override nút Positive để validate dữ liệu
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String newPin = input.getText().toString().trim();
            if (newPin.length() != 6) {
                input.setError("Mã PIN phải đủ 6 số");
            } else {
                savePinToFirestore(uid, newPin, dialog);
            }
        });
    }

    private void savePinToFirestore(String uid, String newPin, AlertDialog dialog) {
        db.collection("users").document(uid)
                .update("pin", newPin)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Tạo PIN thành công!", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    // =============================================================
    // KHU VỰC LOGIC: TẢI TÀI KHOẢN (GIỮ NGUYÊN)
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
                            accountList.add(acc);

                            // Tìm và lưu số tài khoản Checking (để tạo QR)
                            if ("checking".equals(acc.getType())) {
                                myPrimaryAccountNumber = acc.getAccountNumber();
                            }
                        }
                        adapter.notifyDataSetChanged();
                    }
                });
    }

    // =============================================================
    // KHU VỰC LOGIC: HIỂN THỊ MÃ QR CÁ NHÂN (GIỮ NGUYÊN)
    // =============================================================

    private void showMyQrDialog() {
        if (myPrimaryAccountNumber == null) {
            Toast.makeText(this, "Đang tải thông tin tài khoản, vui lòng thử lại sau!", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        // Nạp layout dialog_my_qr.xml
        View view = getLayoutInflater().inflate(R.layout.dialog_my_qr, null);
        builder.setView(view);
        AlertDialog dialog = builder.create();

        ImageView ivQr = view.findViewById(R.id.ivMyQrCode);
        TextView tvAccNum = view.findViewById(R.id.tvMyAccountNumberQr);
        Button btnClose = view.findViewById(R.id.btnCloseDialog);


        // Hiển thị số tài khoản
        tvAccNum.setText("STK: " + myPrimaryAccountNumber);

        // Tạo mã QR từ số tài khoản bằng Helper
        Bitmap qrBitmap = QRGeneratorHelper.generateQRCode(myPrimaryAccountNumber, 500, 500);

        if (qrBitmap != null) {
            ivQr.setImageBitmap(qrBitmap);
        } else {
            Toast.makeText(this, "Lỗi tạo mã QR", Toast.LENGTH_SHORT).show();
        }

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }
}