package com.example.myapplication.ui.officer;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType; // [MỚI]
import android.widget.Button;
import android.widget.EditText; // [MỚI]
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog; // [MỚI]
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.auth.LoginActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class OfficerMainActivity extends AppCompatActivity {

    // [MỚI] Mã bảo mật để vào xem Log
    private static final String SECRET_ADMIN_CODE = "99998888";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_main);

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // Setup Views (Giữ nguyên các view cũ)
        TextView tvName = findViewById(R.id.tvOfficerName);
        CardView btnCreate = findViewById(R.id.cardCreateCustomer);
        CardView btnList = findViewById(R.id.cardManageCustomers);
        CardView btnRates = findViewById(R.id.cardManageRates);
        CardView btnEkycApproval = findViewById(R.id.cardEkycApproval);
        Button btnLogout = findViewById(R.id.btnLogoutOfficer);

        // [MỚI] Ánh xạ nút Log Hệ Thống
        CardView btnSystemLog = findViewById(R.id.cardSystemLog);

        // Load info (Giữ nguyên logic cũ)
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            db.collection("users").document(FirebaseAuth.getInstance().getUid()).get()
                    .addOnSuccessListener(doc -> {
                        User u = doc.toObject(User.class);
                        if (u != null) tvName.setText("Xin chào, " + u.getFullName());
                    });
        }

        // Actions (Giữ nguyên logic cũ)
        btnCreate.setOnClickListener(v -> startActivity(new Intent(this, OfficerCreateCustomerActivity.class)));
        btnList.setOnClickListener(v -> startActivity(new Intent(this, OfficerCustomerListActivity.class)));
        btnRates.setOnClickListener(v -> startActivity(new Intent(this, OfficerManageRatesActivity.class)));
        btnEkycApproval.setOnClickListener(v -> startActivity(new Intent(this, OfficerKycListActivity.class)));

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        // [MỚI] Sự kiện bấm nút Log -> Hiện Dialog nhập mã
        if (btnSystemLog != null) {
            btnSystemLog.setOnClickListener(v -> showSecurityDialog());
        }
    }

    // [MỚI] Hàm hiển thị Dialog nhập mã PIN
    private void showSecurityDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Bảo mật hệ thống");
        builder.setMessage("Vui lòng nhập mã Admin Code để truy cập:");
        builder.setCancelable(false);

        // Tạo ô nhập password
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setHint("Nhập mã 8 số...");
        input.setPadding(50, 30, 50, 30);
        builder.setView(input);

        // Nút Xác nhận
        builder.setPositiveButton("XÁC NHẬN", (dialog, which) -> {
            String code = input.getText().toString().trim();
            if (code.equals(SECRET_ADMIN_CODE)) {
                // Đúng mã -> Mở màn hình Log (AdminLogActivity)
                Toast.makeText(this, "Truy cập thành công!", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(OfficerMainActivity.this, AdminLogActivity.class);
                startActivity(intent);
            } else {
                // Sai mã
                Toast.makeText(this, "Mã bảo mật SAI!", Toast.LENGTH_LONG).show();
            }
        });

        // Nút Đóng
        builder.setNegativeButton("Đóng", (dialog, which) -> dialog.dismiss());

        builder.show();
    }
}