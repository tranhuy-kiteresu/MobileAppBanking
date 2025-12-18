package com.example.myapplication.ui.customer;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Request;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.PhoneUtils;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class UserProfileActivity extends AppCompatActivity {

    // --- Views ---
    // Nhóm định danh (Chỉ xem)
    private EditText etName, etId, etDob, etGender, etEmail;

    // Nhóm liên hệ & Công việc (Sửa được)
    private EditText etPhone, etPermanentAddress, etCurrentAddress;
    private EditText etJob, etIncome;

    private TextView tvKycStatus;
    private Button btnChangePass, btnChangePin, btnRequestUpdate;

    // --- Data ---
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
        // 1. Nhóm định danh (Read-only)
        etName = findViewById(R.id.etFullName);
        etId = findViewById(R.id.etIdentityNumber);
        etDob = findViewById(R.id.etDob);
        etGender = findViewById(R.id.etGender);
        etEmail = findViewById(R.id.etEmail); // Email giờ nằm ở đây

        // 2. Nhóm liên hệ & công việc
        etPhone = findViewById(R.id.etPhoneNumber);
        etPermanentAddress = findViewById(R.id.etPermanentAddress);
        etCurrentAddress = findViewById(R.id.etCurrentAddress);
        etJob = findViewById(R.id.etJob);
        etIncome = findViewById(R.id.etIncome);

        // 3. Khác
        tvKycStatus = findViewById(R.id.tvKycStatus);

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
                            // --- Fill Data ---

                            // 1. Định danh
                            etName.setText(currentUserModel.getFullName());
                            etId.setText(currentUserModel.getIdentityNumber());
                            etDob.setText(currentUserModel.getDateOfBirth());
                            etGender.setText(currentUserModel.getGender());
                            etEmail.setText(currentUserModel.getEmail());

                            // 2. Liên hệ & Công việc
                            etPhone.setText(PhoneUtils.formatToDisplay(currentUserModel.getPhoneNumber()));
                            etPermanentAddress.setText(currentUserModel.getPermanentAddress());
                            etCurrentAddress.setText(currentUserModel.getCurrentAddress());
                            etJob.setText(currentUserModel.getJobTitle());
                            etIncome.setText(String.format("%.0f", currentUserModel.getMonthlyIncome()));

                            // 3. Trạng thái KYC
                            if (tvKycStatus != null) {
                                String status = currentUserModel.getKycStatus();
                                tvKycStatus.setText("Trạng thái: " + (status != null ? status.toUpperCase() : "CHƯA KYC"));
                            }

                            // Nếu đã Verified, vẫn cho sửa SĐT/Địa chỉ, nhưng không cho sửa Tên/CCCD (đã set enable=false trong XML rồi)
                        }
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi tải dữ liệu: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    // =================================================================================
    // LOGIC GỬI YÊU CẦU CẬP NHẬT (Đã loại bỏ Email)
    // =================================================================================
    private void handleProfileUpdateRequest() {
        if (currentUserModel == null) return;

        // Lấy dữ liệu từ màn hình
        String newPermanentAddr = etPermanentAddress.getText().toString().trim();
        String newCurrentAddr = etCurrentAddress.getText().toString().trim();
        String newJob = etJob.getText().toString().trim();

        String incomeStr = etIncome.getText().toString().trim();
        double newIncome = incomeStr.isEmpty() ? 0 : Double.parseDouble(incomeStr);

        // Xử lý SĐT
        String rawPhone = etPhone.getText().toString().trim();
        String dbPhone = PhoneUtils.formatToDatabase(rawPhone);

        // So sánh để tìm sự thay đổi
        Map<String, Object> changes = new HashMap<>();

        if (!newPermanentAddr.equals(currentUserModel.getPermanentAddress()))
            changes.put("permanentAddress", newPermanentAddr);

        if (!newCurrentAddr.equals(currentUserModel.getCurrentAddress()))
            changes.put("currentAddress", newCurrentAddr);

        if (!newJob.equals(currentUserModel.getJobTitle()))
            changes.put("jobTitle", newJob);

        if (newIncome != currentUserModel.getMonthlyIncome())
            changes.put("monthlyIncome", newIncome);

        if (!dbPhone.equals(currentUserModel.getPhoneNumber()))
            changes.put("phoneNumber", dbPhone);

        // [LƯU Ý] Đã xóa phần kiểm tra Email tại đây.
        // Email là định danh không thể thay đổi qua App.

        if (changes.isEmpty()) {
            Toast.makeText(this, "Bạn chưa thay đổi thông tin nào", Toast.LENGTH_SHORT).show();
            return;
        }

        // Tạo Request
        String requestId = UUID.randomUUID().toString();
        Request request = new Request(
                requestId,
                currentUserModel.getUid(),
                currentUserModel.getFullName(),
                dbPhone,
                "PROFILE_UPDATE",
                changes
        );

        // Gửi lên Firestore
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

    // --- DIALOG ĐỔI PASS ---
    private void showChangePasswordDialog() {
        if (currentUserModel == null) return;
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

            if (currentUserModel.getPin() != null && !enteredPin.equals(currentUserModel.getPin())) {
                etVerifyPin.setError("Mã PIN không đúng!");
                return;
            }
            if (newPass.length() < 6) {
                etNewPass.setError("Mật khẩu quá ngắn");
                return;
            }
            if (!newPass.equals(confirmPass)) {
                etConfirmPass.setError("Mật khẩu không khớp");
                return;
            }

            FirebaseUser user = mAuth.getCurrentUser();
            if (user != null && user.getEmail() != null) {
                AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), oldPass);
                user.reauthenticate(credential).addOnSuccessListener(aVoid -> {
                    user.updatePassword(newPass).addOnSuccessListener(aVoid1 -> {
                        Toast.makeText(this, "Đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }).addOnFailureListener(e -> etOldPass.setError("Mật khẩu hiện tại không đúng!"));
            }
        });
        dialog.show();
    }

    // --- DIALOG ĐỔI PIN ---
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

            String currentRealPin = currentUserModel.getPin();
            if (currentRealPin != null && !currentRealPin.equals(oldPin)) {
                etOldPin.setError("Mã PIN hiện tại không đúng");
                return;
            }
            if (newPin.length() != 6) {
                etNewPin.setError("PIN phải đủ 6 số");
                return;
            }
            if (!newPin.equals(confirmPin)) {
                etConfirmPin.setError("PIN không khớp");
                return;
            }

            FirebaseUser user = mAuth.getCurrentUser();
            if (user != null && user.getEmail() != null) {
                AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), enteredPass);
                user.reauthenticate(credential).addOnSuccessListener(aVoid -> {
                    db.collection("users").document(currentUserModel.getUid()).update("pin", newPin)
                            .addOnSuccessListener(aVoid1 -> {
                                Toast.makeText(this, "Đổi Mã PIN thành công!", Toast.LENGTH_SHORT).show();
                                currentUserModel.setPin(newPin);
                                dialog.dismiss();
                            });
                }).addOnFailureListener(e -> etVerifyPass.setError("Mật khẩu đăng nhập không đúng!"));
            }
        });
        dialog.show();
    }
}