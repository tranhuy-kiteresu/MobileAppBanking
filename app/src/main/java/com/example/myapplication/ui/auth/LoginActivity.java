package com.example.myapplication.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout; // Import LinearLayout cho nút tìm ATM
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.customer.CustomerMainActivity;
import com.example.myapplication.ui.customer.MapActivity; // Import MapActivity
import com.example.myapplication.ui.officer.OfficerMainActivity;
import com.example.myapplication.utils.SeedHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private Button btnLogin;
    private TextView tvRegisterLink;
    private LinearLayout btnFindAtm; // Khai báo nút Tìm ATM

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        SeedHelper.seedAtmsToFirebase();
        SeedHelper.seedBranchesToFirebase();
        SeedHelper.seedBillsToFirebase();
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Ánh xạ View
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        tvRegisterLink = findViewById(R.id.tvRegisterLink);
        btnFindAtm = findViewById(R.id.btnFindAtm); // Ánh xạ nút Tìm ATM từ layout

        // Sự kiện Đăng nhập
        btnLogin.setOnClickListener(v -> handleLogin());

        // Sự kiện chuyển qua Đăng ký
        tvRegisterLink.setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
        });

        // Sự kiện nút Tìm ATM (Không cần đăng nhập)
        if (btnFindAtm != null) {
            btnFindAtm.setOnClickListener(v -> {
                Intent intent = new Intent(LoginActivity.this, MapActivity.class);
                startActivity(intent);
            });
        }
    }

    private void handleLogin() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show();
            return;
        }

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        // Lấy UID an toàn
                        if (mAuth.getCurrentUser() != null) {
                            checkUserStatus(mAuth.getCurrentUser().getUid());
                        }
                    } else {
                        String errorMsg = task.getException() != null ? task.getException().getMessage() : "Lỗi không xác định";
                        Toast.makeText(this, "Đăng nhập thất bại: " + errorMsg, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void checkUserStatus(String uid) {
        db.collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (!documentSnapshot.exists()) return;

                    User user = documentSnapshot.toObject(User.class);
                    if (user == null) return;

                    // 1. Nếu là Nhân viên -> Vào màn hình Officer
                    if ("officer".equals(user.getRole())) {
                        navigate(OfficerMainActivity.class);
                        return;
                    }

                    // 2. Nếu là Khách hàng -> Kiểm tra trạng thái KYC
                    String status = user.getKycStatus();

                    if ("verified".equals(status)) {
                        navigate(CustomerMainActivity.class);
                    }
                    else if ("submitted_for_review".equals(status)) {
                        showPendingAlert();
                    }
                    else if ("rejected".equals(status)) {
                        // Bị từ chối -> Hiện lý do & Cho phép sửa
                        String reason = user.getRejectionReason();
                        if (reason == null) reason = "Thông tin không hợp lệ.";
                        showRejectedAlert(reason);
                    }
                    else {
                        // Chưa nộp hồ sơ hoặc pending -> Vào làm KYC
                        Toast.makeText(this, "Bạn cần hoàn tất hồ sơ!", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(LoginActivity.this, KycActivity.class);
                        startActivity(intent);
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi kết nối: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    mAuth.signOut();
                });
    }

    private void navigate(Class<?> targetActivity) {
        Intent intent = new Intent(this, targetActivity);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void showPendingAlert() {
        mAuth.signOut();
        new AlertDialog.Builder(this)
                .setTitle("Hồ sơ đang chờ duyệt")
                .setMessage("Yêu cầu của bạn đang được xử lý. Vui lòng quay lại sau.")
                .setPositiveButton("Đã hiểu", null)
                .setCancelable(false)
                .show();
    }

    private void showRejectedAlert(String reason) {
        new AlertDialog.Builder(this)
                .setTitle("Hồ sơ bị từ chối")
                .setMessage("Lý do: " + reason + "\n\nBạn cần cập nhật lại thông tin hoặc hình ảnh để được xét duyệt lại.")
                .setPositiveButton("Sửa hồ sơ ngay", (dialog, which) -> {
                    // Chuyển sang màn hình EditProfileActivity
                    // (Lưu ý: Bạn cần chắc chắn đã tạo file EditProfileActivity.java rồi nhé)
                    try {
                        Intent intent = new Intent(LoginActivity.this, EditProfileActivity.class);
                        startActivity(intent);
                        finish();
                    } catch (Exception e) {
                        // Fallback nếu chưa có EditProfileActivity thì về lại KycActivity
                        Intent intent = new Intent(LoginActivity.this, KycActivity.class);
                        startActivity(intent);
                        finish();
                    }
                })
                .setNegativeButton("Đăng xuất", (dialog, which) -> {
                    mAuth.signOut();
                })
                .setCancelable(false)
                .show();
    }
}