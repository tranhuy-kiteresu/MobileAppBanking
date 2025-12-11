package com.example.myapplication.ui.officer;

import android.os.Bundle;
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

        if (userUid == null) {
            Toast.makeText(this, "Lỗi: Không tìm thấy UID", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Ánh xạ View
        tvName = findViewById(R.id.tvName);
        tvPhone = findViewById(R.id.tvPhone);
        tvEmail = findViewById(R.id.tvEmail);
        imgIdCard = findViewById(R.id.imgIdCard);
        imgFace = findViewById(R.id.imgFace);
        btnApprove = findViewById(R.id.btnApprove);
        btnReject = findViewById(R.id.btnReject);

        // Load dữ liệu
        loadUserInfo();

        // Sự kiện Duyệt
        btnApprove.setOnClickListener(v -> updateKycStatus("verified", null));

        // Sự kiện Từ chối (Hiện dialog nhập lý do)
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

                        // Load ảnh bằng Glide
                        if (user.getIdCardUrl() != null && !user.getIdCardUrl().isEmpty()) {
                            Glide.with(this).load(user.getIdCardUrl())
                                    .placeholder(android.R.drawable.ic_menu_camera)
                                    .into(imgIdCard);
                        }
                        if (user.getFaceUrl() != null && !user.getFaceUrl().isEmpty()) {
                            Glide.with(this).load(user.getFaceUrl())
                                    .placeholder(android.R.drawable.ic_menu_camera)
                                    .into(imgFace);
                        }
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi load: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void showRejectDialog() {
        final EditText input = new EditText(this);
        input.setHint("Nhập lý do từ chối (VD: Ảnh mờ)...");

        new AlertDialog.Builder(this)
                .setTitle("Từ chối hồ sơ")
                .setMessage("Vui lòng nhập lý do để khách hàng biết và sửa lại:")
                .setView(input)
                .setPositiveButton("Xác nhận từ chối", (dialog, which) -> {
                    String reason = input.getText().toString().trim();
                    if (reason.isEmpty()) reason = "Hồ sơ không đạt yêu cầu chung.";
                    updateKycStatus("rejected", reason);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void updateKycStatus(String status, String reason) {
        // Disable nút để tránh bấm nhiều lần
        btnApprove.setEnabled(false);
        btnReject.setEnabled(false);

        Map<String, Object> updates = new HashMap<>();
        updates.put("kycStatus", status);

        // Nếu từ chối thì lưu thêm lý do
        if (reason != null) {
            updates.put("rejectionReason", reason);
        }

        db.collection("users").document(userUid)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    String msg = status.equals("verified") ? "Đã duyệt thành công!" : "Đã từ chối hồ sơ.";
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                    finish(); // Quay về danh sách
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi cập nhật: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    btnApprove.setEnabled(true);
                    btnReject.setEnabled(true);
                });
    }
}