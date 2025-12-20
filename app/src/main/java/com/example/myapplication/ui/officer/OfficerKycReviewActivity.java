package com.example.myapplication.ui.officer;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.AdminLogHelper; // [MỚI] Import
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Random;

public class OfficerKycReviewActivity extends AppCompatActivity {

    private ImageView imgIdCard, imgFace;
    private TextView tvName, tvEmail, tvPhone, tvStatus, tvIdentity, tvDob, tvGender;
    private Button btnApprove, btnReject;
    private LinearLayout layoutActions;

    private FirebaseFirestore db;
    private String uid;
    private String requestId;
    private User currentUser;
    private boolean isHistoryMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_kyc_review);

        db = FirebaseFirestore.getInstance();

        Intent intent = getIntent();
        uid = intent.getStringExtra("uid");
        requestId = intent.getStringExtra("request_id");
        isHistoryMode = intent.getBooleanExtra("is_history", false);

        initViews();

        if (uid != null) {
            loadUserData();
        } else {
            Toast.makeText(this, "Lỗi: Không tìm thấy ID người dùng", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void initViews() {
        imgIdCard = findViewById(R.id.imgIdCardReview);
        imgFace = findViewById(R.id.imgFaceReview);
        tvName = findViewById(R.id.tvReviewName);
        tvEmail = findViewById(R.id.tvReviewEmail);
        tvPhone = findViewById(R.id.tvReviewPhone);
        tvStatus = findViewById(R.id.tvReviewStatus);

        tvIdentity = findViewById(R.id.tvReviewIdentity);
        tvDob = findViewById(R.id.tvReviewDob);
        tvGender = findViewById(R.id.tvReviewGender);

        btnApprove = findViewById(R.id.btnApproveKyc);
        btnReject = findViewById(R.id.btnRejectKyc);
        layoutActions = findViewById(R.id.layoutKycActions);

        if (isHistoryMode) {
            layoutActions.setVisibility(View.GONE);
        }

        btnApprove.setOnClickListener(v -> showConfirmDialog(true));
        btnReject.setOnClickListener(v -> showConfirmDialog(false));
    }

    private void loadUserData() {
        db.collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        currentUser = documentSnapshot.toObject(User.class);
                        if (currentUser != null) {
                            displayData();
                        }
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi tải dữ liệu: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void displayData() {
        tvName.setText(currentUser.getFullName());
        tvEmail.setText("Email: " + currentUser.getEmail());
        tvPhone.setText("SĐT: " + currentUser.getPhoneNumber());

        String idInfo = currentUser.getIdentityNumber();
        String dobInfo = currentUser.getDateOfBirth();
        String genderInfo = currentUser.getGender();

        tvIdentity.setText("CCCD: " + (idInfo != null ? idInfo : "Chưa cập nhật"));
        tvDob.setText("Ngày sinh: " + (dobInfo != null ? dobInfo : "Chưa cập nhật"));
        tvGender.setText("Giới tính: " + (genderInfo != null ? genderInfo : "Chưa cập nhật"));

        String statusDisplay = "Chờ duyệt";
        if ("verified".equals(currentUser.getKycStatus())) statusDisplay = "Đã xác thực";
        else if ("rejected".equals(currentUser.getKycStatus())) statusDisplay = "Đã từ chối";

        tvStatus.setText("Trạng thái: " + statusDisplay);

        if (currentUser.getIdCardUrl() != null && !currentUser.getIdCardUrl().isEmpty()) {
            Glide.with(this).load(currentUser.getIdCardUrl()).into(imgIdCard);
        }
        if (currentUser.getFaceUrl() != null && !currentUser.getFaceUrl().isEmpty()) {
            Glide.with(this).load(currentUser.getFaceUrl()).into(imgFace);
        }
    }

    private void showConfirmDialog(boolean isApprove) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(isApprove ? "Xác nhận duyệt" : "Xác nhận từ chối");

        if (isApprove) {
            builder.setMessage("Bạn chắc chắn muốn duyệt tài khoản này và mở quyền truy cập?");
            builder.setPositiveButton("Duyệt", (dialog, which) -> approveAccount());
        } else {
            final EditText input = new EditText(this);
            input.setHint("Nhập lý do từ chối...");
            builder.setView(input);
            builder.setPositiveButton("Từ chối", (dialog, which) -> {
                String reason = input.getText().toString().trim();
                if (reason.isEmpty()) reason = "Hồ sơ không đạt yêu cầu";
                rejectAccount(reason);
            });
        }

        builder.setNegativeButton("Hủy", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void approveAccount() {
        String accountNumber = "10" + (10000000 + new Random().nextInt(90000000));
        Account newAccount = new Account(accountNumber, uid, "checking", 0);

        db.runBatch(batch -> {
            batch.update(db.collection("users").document(uid),
                    "kycStatus", "verified",
                    "rejectionReason", null
            );
            batch.set(db.collection("accounts").document(accountNumber), newAccount);

            if (requestId != null) {
                batch.update(db.collection("requests").document(requestId),
                        "status", "approved",
                        "processedAt", Timestamp.now()
                );
            }
        }).addOnSuccessListener(aVoid -> {
            // [MỚI] GHI LOG DUYỆT KYC
            AdminLogHelper.saveLog(
                    "KYC_APPROVE",
                    uid,
                    "Xác thực danh tính thành công",
                    "Đã mở tài khoản thanh toán: " + accountNumber
            );

            Toast.makeText(this, "Đã duyệt và mở tài khoản thành công!", Toast.LENGTH_LONG).show();
            finish();
        }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void rejectAccount(String reason) {
        db.runBatch(batch -> {
            batch.update(db.collection("users").document(uid),
                    "kycStatus", "rejected",
                    "rejectionReason", reason
            );

            if (requestId != null) {
                batch.update(db.collection("requests").document(requestId),
                        "status", "rejected",
                        "officerNote", reason,
                        "processedAt", Timestamp.now()
                );
            }
        }).addOnSuccessListener(aVoid -> {
            // [MỚI] GHI LOG TỪ CHỐI KYC
            AdminLogHelper.saveLog(
                    "KYC_REJECT",
                    uid,
                    "Từ chối eKYC",
                    "Lý do: " + reason
            );

            Toast.makeText(this, "Đã từ chối hồ sơ.", Toast.LENGTH_SHORT).show();
            finish();
        }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}