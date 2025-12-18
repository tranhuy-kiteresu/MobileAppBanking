package com.example.myapplication.ui.officer;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.auth.LoginActivity;
// [QUAN TRỌNG] Import file Dialog nhập PIN bạn đã tạo trước đó
// (Kiểm tra lại package của file PinConfirmDialog trong dự án của bạn nhé)
import com.example.myapplication.ui.customer.PinConfirmDialog;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

// [BƯỚC 1] Implement Interface OnPinListener để nhận kết quả từ bàn phím
public class OfficerMainActivity extends AppCompatActivity implements PinConfirmDialog.OnPinListener {

    // [LƯU Ý] Đổi thành 6 số để khớp với giao diện Dialog 6 chấm tròn
    private static final String SECRET_ADMIN_CODE = "999988";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_main);

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // --- ÁNH XẠ VIEW ---
        TextView tvName = findViewById(R.id.tvOfficerName);

        View btnCreate = findViewById(R.id.cardCreateCustomer);
        View btnList = findViewById(R.id.cardManageCustomers);
        View btnRates = findViewById(R.id.cardManageRates);
        View btnEkycApproval = findViewById(R.id.cardEkycApproval);
        View btnSystemLog = findViewById(R.id.cardSystemLog);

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

        // [BƯỚC 2] Thay thế Dialog cũ bằng PinConfirmDialog
        if (btnSystemLog != null) {
            btnSystemLog.setOnClickListener(v -> showSecurityPinDialog());
        }
    }

    // Hàm hiển thị Dialog nhập PIN (Tái sử dụng)
    private void showSecurityPinDialog() {
        PinConfirmDialog dialog = new PinConfirmDialog();
        dialog.setListener(this); // Đăng ký lắng nghe kết quả trả về
        dialog.show(getSupportFragmentManager(), "SecurityPinDialog");
    }

    // [BƯỚC 3] Nhận kết quả mã PIN nhập từ Dialog
    @Override
    public void onPinEntered(String pin) {
        if (pin.equals(SECRET_ADMIN_CODE)) {
            // Đúng mã -> Mở màn hình Log
            Toast.makeText(this, "Xác thực Admin thành công!", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(OfficerMainActivity.this, AdminLogActivity.class);
            startActivity(intent);
        } else {
            // Sai mã
            Toast.makeText(this, "Mã bảo mật không đúng!", Toast.LENGTH_LONG).show();
        }
    }
}