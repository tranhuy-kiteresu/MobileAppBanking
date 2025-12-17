package com.example.myapplication.ui.officer;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View; // [QUAN TRỌNG] Thêm import này
import android.widget.EditText;
import android.widget.ImageButton; // [QUAN TRỌNG] Đổi từ Button sang ImageButton
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.auth.LoginActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class OfficerMainActivity extends AppCompatActivity {

    // Mã bảo mật để vào xem Log
    private static final String SECRET_ADMIN_CODE = "99998888";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_main);

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // --- ÁNH XẠ VIEW (ĐÃ SỬA LẠI KIỂU DỮ LIỆU) ---

        TextView tvName = findViewById(R.id.tvOfficerName);

        // [SỬA] Các nút chức năng trong XML mới là LinearLayout -> Khai báo là View cho tổng quát
        View btnCreate = findViewById(R.id.cardCreateCustomer);
        View btnList = findViewById(R.id.cardManageCustomers);
        View btnRates = findViewById(R.id.cardManageRates);
        View btnEkycApproval = findViewById(R.id.cardEkycApproval);
        View btnSystemLog = findViewById(R.id.cardSystemLog);

        // [SỬA] Nút đăng xuất trong XML mới là ImageButton
        ImageButton btnLogout = findViewById(R.id.btnLogoutOfficer);

        // Load info
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            db.collection("users").document(FirebaseAuth.getInstance().getUid()).get()
                    .addOnSuccessListener(doc -> {
                        User u = doc.toObject(User.class);
                        if (u != null) tvName.setText("Xin chào, " + u.getFullName());
                    });
        }

        // --- CÀI ĐẶT SỰ KIỆN CLICK ---

        // Kiểm tra null để tránh lỗi nếu quên sửa ID bên XML
        if (btnCreate != null)
            btnCreate.setOnClickListener(v -> startActivity(new Intent(this, OfficerCreateCustomerActivity.class)));

        if (btnList != null)
            btnList.setOnClickListener(v -> startActivity(new Intent(this, OfficerCustomerListActivity.class)));

        if (btnRates != null)
            btnRates.setOnClickListener(v -> startActivity(new Intent(this, OfficerManageRatesActivity.class)));

        if (btnEkycApproval != null)
            btnEkycApproval.setOnClickListener(v -> startActivity(new Intent(this, OfficerKycListActivity.class)));

        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                FirebaseAuth.getInstance().signOut();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            });
        }

        if (btnSystemLog != null) {
            btnSystemLog.setOnClickListener(v -> showSecurityDialog());
        }
    }

    // Hàm hiển thị Dialog nhập mã PIN (Giữ nguyên)
    private void showSecurityDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Bảo mật hệ thống");
        builder.setMessage("Vui lòng nhập mã Admin Code để truy cập:");
        builder.setCancelable(false);

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setHint("Nhập mã 8 số...");
        input.setPadding(50, 30, 50, 30);
        builder.setView(input);

        builder.setPositiveButton("XÁC NHẬN", (dialog, which) -> {
            String code = input.getText().toString().trim();
            if (code.equals(SECRET_ADMIN_CODE)) {
                Toast.makeText(this, "Truy cập thành công!", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(OfficerMainActivity.this, AdminLogActivity.class);
                startActivity(intent);
            } else {
                Toast.makeText(this, "Mã bảo mật SAI!", Toast.LENGTH_LONG).show();
            }
        });

        builder.setNegativeButton("Đóng", (dialog, which) -> dialog.dismiss());
        builder.show();
    }
}