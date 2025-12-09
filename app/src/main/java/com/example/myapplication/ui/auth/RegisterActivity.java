package com.example.myapplication.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Date;
import java.util.Random;

public class RegisterActivity extends AppCompatActivity {

    private EditText etFullName, etPhone, etEmail, etPassword;
    private Button btnRegister;
    private TextView tvLoginLink;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etFullName = findViewById(R.id.etFullName);
        etPhone = findViewById(R.id.etPhone);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnRegister = findViewById(R.id.btnRegister);
        tvLoginLink = findViewById(R.id.tvLoginLink);

        btnRegister.setOnClickListener(v -> handleRegister());
        tvLoginLink.setOnClickListener(v -> finish());
    }

    private String formatPhoneNumber(String phone) {
        phone = phone.trim().replaceAll("[\\s-]", "");
        if (phone.startsWith("0")) return "+84" + phone.substring(1);
        if (phone.startsWith("84")) return "+" + phone;
        if (!phone.startsWith("+")) return "+84" + phone;
        return phone;
    }

    private void handleRegister() {
        String name = etFullName.getText().toString().trim();
        String rawPhone = etPhone.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String pass = etPassword.getText().toString().trim();

        if (name.isEmpty() || rawPhone.isEmpty() || email.isEmpty() || pass.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đủ thông tin!", Toast.LENGTH_SHORT).show();
            return;
        }
        if (pass.length() < 6) {
            Toast.makeText(this, "Mật khẩu phải từ 6 ký tự trở lên", Toast.LENGTH_SHORT).show();
            return;
        }

        String formattedPhone = formatPhoneNumber(rawPhone);

        mAuth.createUserWithEmailAndPassword(email, pass)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        String uid = mAuth.getCurrentUser().getUid();
                        saveUserToFirestore(uid, name, email, formattedPhone);
                    } else {
                        Toast.makeText(this, "Lỗi đăng ký: " + task.getException().getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void saveUserToFirestore(String uid, String name, String email, String phone) {
        User newUser = new User(uid, name, email, phone, "customer", new Timestamp(new Date()));

        // Mặc định tạo tài khoản mới là chưa xác minh
        newUser.setKycStatus("pending");

        db.collection("users").document(uid).set(newUser)
                .addOnSuccessListener(aVoid -> createDefaultAccount(uid))
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi lưu User: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void createDefaultAccount(String uid) {
        String accountNumber = "10" + (10000000 + new Random().nextInt(90000000));
        Account newAccount = new Account(accountNumber, uid, "checking", 5000000);

        db.collection("accounts").document(accountNumber).set(newAccount)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Đăng ký thành công! Vui lòng xác minh danh tính.", Toast.LENGTH_SHORT).show();

                    // --- THAY ĐỔI: Chuyển sang màn hình eKYC ---
                    Intent intent = new Intent(this, KycActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                    // -------------------------------------------
                });
    }
}