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
import com.example.myapplication.utils.PhoneUtils; // [MỚI] Import Utils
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
    private EditText etName, etId, etDob, etGender, etPhone; // Thêm etPhone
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
        // Ánh xạ các trường
        etName = findViewById(R.id.etFullName);
        etId = findViewById(R.id.etIdentityNumber);
        etDob = findViewById(R.id.etDob);
        etGender = findViewById(R.id.etGender);

        // Bạn cần đảm bảo layout activity_user_profile.xml có EditText id là etPhoneNumber
        // Nếu chưa có, hãy thêm vào XML. Nếu không muốn sửa XML thì bỏ dòng này.
        //etPhone = findViewById(R.id.etPhoneNumber);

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

                            // [MỚI] Format SĐT 09xx
                            if (etPhone != null) {
                                etPhone.setText(PhoneUtils.formatToDisplay(currentUserModel.getPhoneNumber()));
                            }

                            etAddress.setText(currentUserModel.getCurrentAddress());
                            etJob.setText(currentUserModel.getJobTitle());
                            etIncome.setText(String.valueOf((long)currentUserModel.getMonthlyIncome()));
                        }
                    }
                });
    }

    // ... (Giữ nguyên logic showChangePasswordDialog và showChangePinDialog CŨ) ...
    // ... BẠN COPY LẠI TỪ FILE CŨ CỦA BẠN VÀO ĐÂY ...

    // Tôi viết lại các hàm này ở đây để file hoàn chỉnh, bạn có thể copy đè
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

            if (!enteredPin.equals(currentUserModel.getPin())) {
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
                }).addOnFailureListener(e -> etVerifyPass.setError("Mật khẩu không đúng!"));
            }
        });
        dialog.show();
    }

    // =================================================================================
    // [CẬP NHẬT] 3. LOGIC GỬI YÊU CẦU SỬA HỒ SƠ
    // =================================================================================
    private void handleProfileUpdateRequest() {
        if (currentUserModel == null) return;

        String newAddress = etAddress.getText().toString().trim();
        String newJob = etJob.getText().toString().trim();
        String incomeStr = etIncome.getText().toString().trim();
        double newIncome = incomeStr.isEmpty() ? 0 : Double.parseDouble(incomeStr);

        // [MỚI] Lấy SĐT từ Input (nếu có) hoặc giữ nguyên số cũ
        String rawPhone = (etPhone != null) ? etPhone.getText().toString().trim() : PhoneUtils.formatToDisplay(currentUserModel.getPhoneNumber());
        // Chuyển về +84
        String dbPhone = PhoneUtils.formatToDatabase(rawPhone);

        Map<String, Object> changes = new HashMap<>();
        if (!newAddress.equals(currentUserModel.getCurrentAddress())) changes.put("currentAddress", newAddress);
        if (!newJob.equals(currentUserModel.getJobTitle())) changes.put("jobTitle", newJob);
        if (newIncome != currentUserModel.getMonthlyIncome()) changes.put("monthlyIncome", newIncome);
        // Nếu SĐT thay đổi, thêm vào changes
        if (!dbPhone.equals(currentUserModel.getPhoneNumber())) changes.put("phoneNumber", dbPhone);

        if (changes.isEmpty()) {
            Toast.makeText(this, "Bạn chưa thay đổi thông tin nào", Toast.LENGTH_SHORT).show();
            return;
        }

        String requestId = UUID.randomUUID().toString();

        // [QUAN TRỌNG] Gửi SĐT thật vào Request
        Request request = new Request(
                requestId,
                currentUserModel.getUid(),
                currentUserModel.getFullName(),
                dbPhone,             // Gửi SĐT +84
                "PROFILE_UPDATE",    // Type này phải khớp với bên Officer check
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