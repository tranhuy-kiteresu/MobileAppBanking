package com.example.myapplication.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.customer.CustomerMainActivity;
import com.example.myapplication.ui.officer.OfficerMainActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private Button btnLogin;
    private TextView tvRegisterLink;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        tvRegisterLink = findViewById(R.id.tvRegisterLink);

        btnLogin.setOnClickListener(v -> handleLogin());

        tvRegisterLink.setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
        });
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
                        checkUserStatus(mAuth.getCurrentUser().getUid());
                    } else {
                        Toast.makeText(this, "Đăng nhập thất bại: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void checkUserStatus(String uid) {
        db.collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (!documentSnapshot.exists()) return;

                    User user = documentSnapshot.toObject(User.class);
                    if (user == null) return;

                    if ("officer".equals(user.getRole())) {
                        navigate(OfficerMainActivity.class);
                        return;
                    }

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
                        // Chưa nộp bao giờ -> Vào KycActivity
                        Toast.makeText(this, "Bạn cần hoàn tất hồ sơ!", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(LoginActivity.this, KycActivity.class);
                        startActivity(intent);
                        finish(); // Không finish ở đây nếu bạn muốn user back lại login, nhưng thường là finish để tránh back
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
                    // QUAN TRỌNG: KHÔNG ĐĂNG XUẤT, giữ session để User lấy được thông tin cũ
                    Intent intent = new Intent(LoginActivity.this, EditProfileActivity.class);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Đăng xuất", (dialog, which) -> {
                    mAuth.signOut();
                })
                .setCancelable(false)
                .show();
    }
}