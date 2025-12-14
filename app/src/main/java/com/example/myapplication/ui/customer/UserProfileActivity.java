package com.example.myapplication.ui.customer;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Request;
import com.example.myapplication.model.User;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class UserProfileActivity extends AppCompatActivity {

    // Views
    private EditText etName, etId, etDob, etGender;
    private EditText etAddress, etJob, etIncome;
    private Button btnChangePass, btnChangePin, btnRequestUpdate;

    // Data
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private User currentUserModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_profile);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        initViews();
        loadUserData();

        btnChangePass.setOnClickListener(v -> showChangePasswordDialog());
        btnChangePin.setOnClickListener(v -> showChangePinDialog());
        btnRequestUpdate.setOnClickListener(v -> handleProfileUpdateRequest());
    }

    private void initViews() {
        etName = findViewById(R.id.etFullName);
        etId = findViewById(R.id.etIdentityNumber);
        etDob = findViewById(R.id.etDob);
        etGender = findViewById(R.id.etGender);

        etAddress = findViewById(R.id.etCurrentAddress);
        etJob = findViewById(R.id.etJob);
        etIncome = findViewById(R.id.etIncome);

        btnChangePass = findViewById(R.id.btnChangePassword);
        btnChangePin = findViewById(R.id.btnChangePin);
        btnRequestUpdate = findViewById(R.id.btnRequestUpdate);
    }

    private void loadUserData() {
        if (mAuth.getCurrentUser() == null) return;
        String uid = mAuth.getCurrentUser().getUid();

        db.collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        currentUserModel = documentSnapshot.toObject(User.class);
                        if (currentUserModel != null) {
                            etName.setText(currentUserModel.getFullName());
                            etId.setText(currentUserModel.getIdentityNumber());
                            etDob.setText(currentUserModel.getDateOfBirth());
                            etGender.setText(currentUserModel.getGender());

                            etAddress.setText(currentUserModel.getCurrentAddress());
                            etJob.setText(currentUserModel.getJobTitle());
                            etIncome.setText(String.valueOf((long)currentUserModel.getMonthlyIncome()));
                        }
                    }
                });
    }

    // =================================================================================
    // 1. LOGIC ĐỔI MẬT KHẨU (Cần nhập: PIN cũ + Pass cũ + Pass mới)
    // =================================================================================
    private void showChangePasswordDialog() {
        if (currentUserModel == null) {
            Toast.makeText(this, "Đang tải dữ liệu...", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_change_password, null);
        builder.setView(view);
        AlertDialog dialog = builder.create();

        EditText etVerifyPin = view.findViewById(R.id.etVerifyPin);
        EditText etOldPass = view.findViewById(R.id.etOldPass);
        EditText etNewPass = view.findViewById(R.id.etNewPass);
        EditText etConfirmPass = view.findViewById(R.id.etConfirmPass);
        Button btnSave = view.findViewById(R.id.btnSavePass);

        btnSave.setOnClickListener(v -> {
            String enteredPin = etVerifyPin.getText().toString().trim();
            String oldPass = etOldPass.getText().toString();
            String newPass = etNewPass.getText().toString();
            String confirmPass = etConfirmPass.getText().toString();

            // B1: Check PIN (Local check)
            if (!enteredPin.equals(currentUserModel.getPin())) {
                etVerifyPin.setError("Mã PIN không đúng!");
                return;
            }

            // B2: Check Pass mới
            if (newPass.length() < 6) {
                etNewPass.setError("Mật khẩu quá ngắn");
                return;
            }
            if (!newPass.equals(confirmPass)) {
                etConfirmPass.setError("Mật khẩu không khớp");
                return;
            }

            // B3: Check Pass cũ (Server check) & Update
            FirebaseUser user = mAuth.getCurrentUser();
            if (user != null && user.getEmail() != null) {
                AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), oldPass);

                // Re-authenticate
                user.reauthenticate(credential).addOnSuccessListener(aVoid -> {
                    // Pass cũ đúng -> Đổi pass mới
                    user.updatePassword(newPass).addOnSuccessListener(aVoid1 -> {
                        Toast.makeText(this, "Đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }).addOnFailureListener(e -> {
                    etOldPass.setError("Mật khẩu hiện tại không đúng!");
                });
            }
        });
        dialog.show();
    }

    // =================================================================================
    // 2. LOGIC ĐỔI MÃ PIN (Cần nhập: Pass cũ + PIN cũ + PIN mới)
    // =================================================================================
    private void showChangePinDialog() {
        if (currentUserModel == null) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_change_pin, null);
        builder.setView(view);
        AlertDialog dialog = builder.create();

        EditText etVerifyPass = view.findViewById(R.id.etVerifyPass);
        EditText etOldPin = view.findViewById(R.id.etOldPin);
        EditText etNewPin = view.findViewById(R.id.etNewPin);
        EditText etConfirmPin = view.findViewById(R.id.etConfirmPin);
        Button btnSave = view.findViewById(R.id.btnSavePin);

        btnSave.setOnClickListener(v -> {
            String enteredPass = etVerifyPass.getText().toString();
            String oldPin = etOldPin.getText().toString().trim();
            String newPin = etNewPin.getText().toString().trim();
            String confirmPin = etConfirmPin.getText().toString().trim();

            // B1: Check PIN cũ (Local check)
            // Nếu user chưa có PIN (lần đầu) thì bỏ qua check PIN cũ hoặc yêu cầu nhập null/trống
            String currentRealPin = currentUserModel.getPin();
            if (currentRealPin != null && !currentRealPin.equals(oldPin)) {
                etOldPin.setError("Mã PIN hiện tại không đúng");
                return;
            }

            // B2: Check PIN mới
            if (newPin.length() != 6) {
                etNewPin.setError("PIN phải đủ 6 số");
                return;
            }
            if (!newPin.equals(confirmPin)) {
                etConfirmPin.setError("PIN không khớp");
                return;
            }

            // B3: Check Pass (Server check) & Update PIN
            FirebaseUser user = mAuth.getCurrentUser();
            if (user != null && user.getEmail() != null) {
                AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), enteredPass);

                // Re-authenticate để xác minh chính chủ
                user.reauthenticate(credential).addOnSuccessListener(aVoid -> {
                    // Pass đúng -> Update PIN lên Firestore
                    db.collection("users").document(currentUserModel.getUid())
                            .update("pin", newPin)
                            .addOnSuccessListener(aVoid1 -> {
                                Toast.makeText(this, "Đổi Mã PIN thành công!", Toast.LENGTH_SHORT).show();
                                currentUserModel.setPin(newPin); // Update Local
                                dialog.dismiss();
                            })
                            .addOnFailureListener(e -> Toast.makeText(this, "Lỗi Server: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }).addOnFailureListener(e -> {
                    etVerifyPass.setError("Mật khẩu đăng nhập không đúng!");
                });
            }
        });
        dialog.show();
    }

    // =================================================================================
    // 3. LOGIC GỬI YÊU CẦU SỬA HỒ SƠ (Giữ nguyên)
    // =================================================================================
    private void handleProfileUpdateRequest() {
        if (currentUserModel == null) return;

        String newAddress = etAddress.getText().toString().trim();
        String newJob = etJob.getText().toString().trim();
        String incomeStr = etIncome.getText().toString().trim();
        double newIncome = incomeStr.isEmpty() ? 0 : Double.parseDouble(incomeStr);

        Map<String, Object> changes = new HashMap<>();
        if (!newAddress.equals(currentUserModel.getCurrentAddress())) changes.put("currentAddress", newAddress);
        if (!newJob.equals(currentUserModel.getJobTitle())) changes.put("jobTitle", newJob);
        if (newIncome != currentUserModel.getMonthlyIncome()) changes.put("monthlyIncome", newIncome);

        if (changes.isEmpty()) {
            Toast.makeText(this, "Bạn chưa thay đổi thông tin nào", Toast.LENGTH_SHORT).show();
            return;
        }

        String requestId = UUID.randomUUID().toString();
        Request request = new Request(
                requestId,
                currentUserModel.getUid(),
                currentUserModel.getFullName(),
                "PROFILE_UPDATE",
                changes
        );

        btnRequestUpdate.setEnabled(false);
        btnRequestUpdate.setText("Đang gửi...");

        db.collection("requests").document(requestId).set(request)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Đã gửi yêu cầu! Vui lòng chờ duyệt.", Toast.LENGTH_LONG).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    btnRequestUpdate.setEnabled(true);
                    btnRequestUpdate.setText("GỬI YÊU CẦU CẬP NHẬT");
                    Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}