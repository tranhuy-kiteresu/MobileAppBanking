package com.example.myapplication.ui.officer;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.PhoneUtils;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public class OfficerKycReviewActivity extends AppCompatActivity {

    private TextView tvName, tvPhone, tvEmail;
    private ImageView imgIdCard, imgFace;
    private Button btnApprove, btnReject;
    private FirebaseFirestore db;
    private String userUid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_kyc_review);

        db = FirebaseFirestore.getInstance();
        userUid = getIntent().getStringExtra("uid");
        boolean isHistory = getIntent().getBooleanExtra("is_history", false);

        if (userUid == null) { finish(); return; }

        tvName = findViewById(R.id.tvName);
        tvPhone = findViewById(R.id.tvPhone);
        tvEmail = findViewById(R.id.tvEmail);
        imgIdCard = findViewById(R.id.imgIdCard);
        imgFace = findViewById(R.id.imgFace);
        btnApprove = findViewById(R.id.btnApprove);
        btnReject = findViewById(R.id.btnReject);

        if (isHistory) {
            btnApprove.setVisibility(View.GONE);
            btnReject.setVisibility(View.GONE);
        }

        loadUserInfo();

        btnApprove.setOnClickListener(v -> updateKycStatus("verified", null));
        btnReject.setOnClickListener(v -> showRejectDialog());
    }

    private void loadUserInfo() {
        db.collection("users").document(userUid).get()
                .addOnSuccessListener(snapshot -> {
                    User user = snapshot.toObject(User.class);
                    if (user != null) {
                        tvName.setText("Tên: " + user.getFullName());
                        tvPhone.setText("SĐT: " + PhoneUtils.formatToDisplay(user.getPhoneNumber()));
                        tvEmail.setText("Email: " + user.getEmail());

                        if (user.getIdCardUrl() != null) Glide.with(this).load(user.getIdCardUrl()).into(imgIdCard);
                        if (user.getFaceUrl() != null) Glide.with(this).load(user.getFaceUrl()).into(imgFace);
                    }
                });
    }

    private void showRejectDialog() {
        final EditText input = new EditText(this);
        input.setHint("Nhập lý do từ chối...");

        new AlertDialog.Builder(this)
                .setTitle("Từ chối hồ sơ")
                .setView(input)
                .setPositiveButton("Xác nhận", (dialog, which) -> {
                    String reason = input.getText().toString().trim();
                    if (reason.isEmpty()) reason = "Hồ sơ không đạt yêu cầu.";
                    updateKycStatus("rejected", reason);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void updateKycStatus(String status, String reason) {
        btnApprove.setEnabled(false);
        btnReject.setEnabled(false);

        Map<String, Object> updates = new HashMap<>();
        updates.put("kycStatus", status);
        if (reason != null) updates.put("rejectionReason", reason);

        db.collection("users").document(userUid).update(updates)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Đã xử lý thành công!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}