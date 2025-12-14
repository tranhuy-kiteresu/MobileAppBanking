package com.example.myapplication.ui.officer;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.MoneyUtils;
import com.example.myapplication.utils.PhoneUtils;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Map;

public class OfficerCustomerDetailActivity extends AppCompatActivity {

    // View Components
    private TextView tvUid, tvEmail, tvAccountNumber, tvBalance;
    // Khai báo đúng các trường trong XML
    private EditText etName, etPhone, etIdentityNumber, etDateOfBirth;
    private EditText etPermanentAddress, etCurrentAddress, etJobTitle, etMonthlyIncome;
    private Spinner spinnerGender;

    private ImageView imgIdCard, imgFace, btnBack;
    private Button btnSave;
    private ProgressBar progressBar;

    private FirebaseFirestore db;
    private String customerUid;
    private User oldUser; // Lưu lại để so sánh log

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_customer_detail);

        db = FirebaseFirestore.getInstance();
        customerUid = getIntent().getStringExtra("uid");

        if (customerUid == null) {
            Toast.makeText(this, "Lỗi: Không tìm thấy khách hàng!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        setupGenderSpinner();
        loadCustomerProfile();
        loadCustomerAccount();

        btnBack.setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> {
            if (validateInputs()) {
                showConfirmationDialog();
            }
        });
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        tvUid = findViewById(R.id.tvUid);
        tvEmail = findViewById(R.id.tvEmail);

        etName = findViewById(R.id.etFullName);
        etPhone = findViewById(R.id.etPhone);

        // Map đúng ID trong layout mới
        etIdentityNumber = findViewById(R.id.etIdentityNumber);
        etDateOfBirth = findViewById(R.id.etDateOfBirth);
        etPermanentAddress = findViewById(R.id.etPermanentAddress);
        etCurrentAddress = findViewById(R.id.etCurrentAddress);
        etJobTitle = findViewById(R.id.etJobTitle);
        etMonthlyIncome = findViewById(R.id.etMonthlyIncome);
        spinnerGender = findViewById(R.id.spinnerGender);

        tvAccountNumber = findViewById(R.id.tvAccountNumber);
        tvBalance = findViewById(R.id.tvBalance);
        imgIdCard = findViewById(R.id.imgIdCardDetail);
        imgFace = findViewById(R.id.imgFaceDetail);
        btnSave = findViewById(R.id.btnSaveChanges);
        progressBar = findViewById(R.id.progressBarDetail);
    }

    private void setupGenderSpinner() {
        String[] genders = {"Nam", "Nữ", "Khác"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, genders);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGender.setAdapter(adapter);
    }

    private void loadCustomerProfile() {
        progressBar.setVisibility(View.VISIBLE);
        db.collection("users").document(customerUid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    progressBar.setVisibility(View.GONE);
                    User user = documentSnapshot.toObject(User.class);

                    if (user != null) {
                        this.oldUser = user; // Lưu thông tin gốc

                        tvUid.setText("UID: " + user.getUid());
                        tvEmail.setText("Email: " + user.getEmail());

                        // Đổ dữ liệu vào ô nhập (Sử dụng Getter đúng của User.java)
                        etName.setText(user.getFullName());
                        etPhone.setText(PhoneUtils.formatToDisplay(user.getPhoneNumber()));

                        if(user.getIdentityNumber() != null) etIdentityNumber.setText(user.getIdentityNumber());
                        if(user.getDateOfBirth() != null) etDateOfBirth.setText(user.getDateOfBirth());

                        if(user.getPermanentAddress() != null) etPermanentAddress.setText(user.getPermanentAddress());
                        if(user.getCurrentAddress() != null) etCurrentAddress.setText(user.getCurrentAddress());

                        if(user.getJobTitle() != null) etJobTitle.setText(user.getJobTitle());

                        // Xử lý thu nhập (double -> String)
                        // Hiển thị dạng số nguyên cho đẹp (VD: 10000000)
                        etMonthlyIncome.setText(String.format("%.0f", user.getMonthlyIncome()));

                        // Spinner Gender
                        if (user.getGender() != null) {
                            if (user.getGender().equalsIgnoreCase("Nam")) spinnerGender.setSelection(0);
                            else if (user.getGender().equalsIgnoreCase("Nữ")) spinnerGender.setSelection(1);
                            else spinnerGender.setSelection(2);
                        }

                        // Load ảnh
                        if (user.getIdCardUrl() != null) Glide.with(this).load(user.getIdCardUrl()).into(imgIdCard);
                        if (user.getFaceUrl() != null) Glide.with(this).load(user.getFaceUrl()).into(imgFace);
                    }
                })
                .addOnFailureListener(e -> progressBar.setVisibility(View.GONE));
    }

    private void loadCustomerAccount() {
        db.collection("accounts")
                .whereEqualTo("ownerId", customerUid)
                .whereEqualTo("type", "checking")
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        Account acc = snapshots.getDocuments().get(0).toObject(Account.class);
                        if (acc != null) {
                            tvAccountNumber.setText(acc.getAccountNumber());
                            tvBalance.setText(MoneyUtils.formatVND(acc.getBalance()));
                        }
                    } else {
                        tvAccountNumber.setText("Chưa có TK thanh toán");
                        tvBalance.setText("---");
                    }
                });
    }

    private boolean validateInputs() {
        if (etName.getText().toString().trim().isEmpty()) { etName.setError("Nhập tên"); return false; }
        if (etPhone.getText().toString().trim().isEmpty()) { etPhone.setError("Nhập SĐT"); return false; }
        if (etIdentityNumber.getText().toString().trim().isEmpty()) { etIdentityNumber.setError("Nhập CCCD"); return false; }
        return true;
    }

    private void showConfirmationDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Xác nhận thay đổi");
        builder.setMessage("Nhập lý do thay đổi (bắt buộc):");

        final EditText inputReason = new EditText(this);
        inputReason.setInputType(InputType.TYPE_CLASS_TEXT);
        builder.setView(inputReason);

        builder.setPositiveButton("LƯU", (dialog, which) -> {
            String reason = inputReason.getText().toString().trim();
            if (!reason.isEmpty()) performBatchUpdate(reason);
            else Toast.makeText(this, "Thiếu lý do!", Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton("Hủy", (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    private void performBatchUpdate(String reason) {
        btnSave.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);

        // 1. Lấy dữ liệu MỚI từ Form
        String newName = etName.getText().toString().trim();
        String newPhone = PhoneUtils.formatToDatabase(etPhone.getText().toString().trim());
        String newIdentity = etIdentityNumber.getText().toString().trim();
        String newDob = etDateOfBirth.getText().toString().trim();
        String newPermAddr = etPermanentAddress.getText().toString().trim();
        String newCurrAddr = etCurrentAddress.getText().toString().trim();
        String newJob = etJobTitle.getText().toString().trim();
        String newGender = spinnerGender.getSelectedItem().toString();

        double newIncome = 0;
        try {
            newIncome = Double.parseDouble(etMonthlyIncome.getText().toString().trim());
        } catch (NumberFormatException e) {
            newIncome = 0; // Mặc định nếu nhập sai
        }

        String officerId = FirebaseAuth.getInstance().getCurrentUser() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getUid() : "unknown";

        // 2. Tạo Log chi tiết (So sánh field theo User.java)
        StringBuilder details = new StringBuilder();
        details.append("Lý do: ").append(reason).append("\n");

        if (!newName.equals(oldUser.getFullName())) details.append("Tên: ").append(oldUser.getFullName()).append(" -> ").append(newName).append("\n");
        if (!newIdentity.equals(oldUser.getIdentityNumber())) details.append("CCCD: ").append(oldUser.getIdentityNumber()).append(" -> ").append(newIdentity).append("\n");
        if (!newPhone.equals(oldUser.getPhoneNumber())) details.append("SĐT: ").append(oldUser.getPhoneNumber()).append(" -> ").append(newPhone).append("\n");
        // ... (Có thể so sánh thêm các trường khác)

        WriteBatch batch = db.batch();

        // 3. Update User (Dùng đúng tên field trong Firestore)
        DocumentReference userRef = db.collection("users").document(customerUid);
        batch.update(userRef,
                "fullName", newName,
                "phoneNumber", newPhone,
                "identityNumber", newIdentity,
                "dateOfBirth", newDob,
                "permanentAddress", newPermAddr,
                "currentAddress", newCurrAddr,
                "jobTitle", newJob,
                "monthlyIncome", newIncome,
                "gender", newGender
        );

        // 4. Ghi Log
        DocumentReference logRef = db.collection("admin_logs").document();
        Map<String, Object> logData = new HashMap<>();
        logData.put("action", "OFFICER_UPDATE_FULL_PROFILE");
        logData.put("officerId", officerId);
        logData.put("targetUserId", customerUid);
        logData.put("timestamp", FieldValue.serverTimestamp());
        logData.put("reason", reason);
        logData.put("details", details.toString());

        batch.set(logRef, logData);

        batch.commit().addOnSuccessListener(aVoid -> {
            progressBar.setVisibility(View.GONE);
            Toast.makeText(this, "Đã lưu toàn bộ thông tin!", Toast.LENGTH_SHORT).show();
            finish();
        }).addOnFailureListener(e -> {
            progressBar.setVisibility(View.GONE);
            btnSave.setEnabled(true);
            Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }
}