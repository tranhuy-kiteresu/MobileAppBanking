package com.example.myapplication.ui.officer;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText; // <-- QUAN TRỌNG: Dùng EditText thường
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.MoneyUtils;
import com.example.myapplication.utils.PhoneUtils;
import com.google.firebase.firestore.FirebaseFirestore;

public class OfficerCustomerDetailActivity extends AppCompatActivity {

    private TextView tvUid, tvEmail, tvAccountNumber, tvBalance;
    private EditText etName, etPhone; // <-- ĐÃ SỬA: Dùng EditText thay vì TextInputEditText
    private ImageView imgIdCard, imgFace;
    private Button btnSave;

    private FirebaseFirestore db;
    private String customerUid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_customer_detail);

        db = FirebaseFirestore.getInstance();
        customerUid = getIntent().getStringExtra("uid");

        if (customerUid == null) {
            Toast.makeText(this, "Lỗi: Không có ID khách hàng", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        loadCustomerProfile();
        loadCustomerAccount();

        btnSave.setOnClickListener(v -> updateCustomerInfo());
    }

    private void initViews() {
        tvUid = findViewById(R.id.tvUid);
        tvEmail = findViewById(R.id.tvEmail);
        tvAccountNumber = findViewById(R.id.tvAccountNumber);
        tvBalance = findViewById(R.id.tvBalance);

        // findViewById sẽ trả về View, ta ép kiểu về EditText là an toàn nhất
        etName = findViewById(R.id.etFullName);
        etPhone = findViewById(R.id.etPhone);

        imgIdCard = findViewById(R.id.imgIdCardDetail);
        imgFace = findViewById(R.id.imgFaceDetail);
        btnSave = findViewById(R.id.btnSaveChanges);
    }

    private void loadCustomerProfile() {
        db.collection("users").document(customerUid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    User user = documentSnapshot.toObject(User.class);
                    if (user != null) {
                        tvUid.setText(user.getUid());
                        tvEmail.setText(user.getEmail());
                        etName.setText(user.getFullName());
                        etPhone.setText(PhoneUtils.formatToDisplay(user.getPhoneNumber()));

                        if (user.getIdCardUrl() != null && !user.getIdCardUrl().isEmpty()) {
                            Glide.with(this).load(user.getIdCardUrl()).into(imgIdCard);
                        }
                        if (user.getFaceUrl() != null && !user.getFaceUrl().isEmpty()) {
                            Glide.with(this).load(user.getFaceUrl()).into(imgFace);
                        }
                    }
                });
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
                        tvAccountNumber.setText("Chưa có TK");
                        tvBalance.setText("0 đ");
                    }
                });
    }

    private void updateCustomerInfo() {
        String newName = etName.getText().toString().trim();
        String rawPhone = etPhone.getText().toString().trim();

        if (newName.isEmpty() || rawPhone.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đủ thông tin", Toast.LENGTH_SHORT).show();
            return;
        }

        String dbPhone = PhoneUtils.formatToDatabase(rawPhone);

        db.collection("users").document(customerUid)
                .update("fullName", newName, "phoneNumber", dbPhone)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Cập nhật thành công!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}