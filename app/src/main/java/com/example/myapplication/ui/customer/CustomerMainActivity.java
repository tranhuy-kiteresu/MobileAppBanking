package com.example.myapplication.ui.customer;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.adapter.AccountAdapter;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.auth.LoginActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.List;

public class  CustomerMainActivity extends AppCompatActivity {

    private static final int TRANSFER_REQUEST_CODE = 101; // Mã định danh cho việc chuyển tiền

    private TextView tvWelcome;
    private RecyclerView rvAccounts;
    private Button btnLogout, btnOpenTransfer, btnHistory;
    private ProgressBar progressBar;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private AccountAdapter adapter;
    private List<Account> accountList;

    private ListenerRegistration accountListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_main);

        // Khởi tạo
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        accountList = new ArrayList<>();

        // Ánh xạ View
        tvWelcome = findViewById(R.id.tvWelcome);
        rvAccounts = findViewById(R.id.rvAccounts);
        btnLogout = findViewById(R.id.btnLogout);
        btnOpenTransfer = findViewById(R.id.btnOpenTransfer);
        btnHistory = findViewById(R.id.btnHistory);
        progressBar = findViewById(R.id.progressBar);
        Button btnDeposit = findViewById(R.id.btnDeposit);
        btnDeposit.setOnClickListener(v -> {
            startActivity(new Intent(this, DepositActivity.class));
        });
        // Cài đặt RecyclerView
        rvAccounts.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AccountAdapter(accountList);
        rvAccounts.setAdapter(adapter);

        // Tải thông tin cá nhân
        loadUserProfile();

        // Sự kiện Click
        btnOpenTransfer.setOnClickListener(v -> {
            // Bắt đầu TransferActivity và chờ kết quả trả về
            Intent intent = new Intent(this, TransferActivity.class);
            startActivityForResult(intent, TRANSFER_REQUEST_CODE);
        });

        btnHistory.setOnClickListener(v -> {
            startActivity(new Intent(this, HistoryActivity.class));
        });

        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Luôn lắng nghe thay đổi tài khoản khi Activity được hiển thị
        startListeningToAccounts();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Ngừng lắng nghe để tiết kiệm tài nguyên khi Activity không còn hiển thị
        if (accountListener != null) {
            accountListener.remove();
        }
    }

    // Xử lý kết quả trả về từ TransferActivity
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == TRANSFER_REQUEST_CODE && resultCode == RESULT_OK) {
            // Giao dịch thành công, chỉ cần thông báo cho người dùng.
            // Dữ liệu sẽ tự động cập nhật nhờ vào `startListeningToAccounts` trong `onStart()`.
            Toast.makeText(this, "Đang cập nhật lại tài khoản...", Toast.LENGTH_SHORT).show();
        }
    }

    private void startListeningToAccounts() {
        if (mAuth.getCurrentUser() == null) {
            // Nếu không có user, xoá sạch danh sách và dừng lại
            if(!accountList.isEmpty()) {
                accountList.clear();
                adapter.notifyDataSetChanged();
            }
            Log.w("Auth", "User is null, cannot listen to accounts.");
            return;
        }
        String uid = mAuth.getCurrentUser().getUid();

        progressBar.setVisibility(View.VISIBLE);

        accountListener = db.collection("accounts")
                .whereEqualTo("ownerId", uid)
                .addSnapshotListener((value, error) -> {
                    progressBar.setVisibility(View.GONE);

                    if (error != null) {
                        Log.e("Firestore", "Listen failed.", error);
                        return;
                    }

                    if (value != null) {
                        accountList.clear();
                        for (QueryDocumentSnapshot doc : value) {
                            accountList.add(doc.toObject(Account.class));
                        }
                        adapter.notifyDataSetChanged();
                    }
                });
    }

    private void loadUserProfile() {
        if (mAuth.getCurrentUser() == null) return;
        String uid = mAuth.getCurrentUser().getUid();

        db.collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        User user = documentSnapshot.toObject(User.class);
                        if (user != null) {
                            tvWelcome.setText("Xin chào, " + user.getFullName());
                        }
                    }
                });
    }
}
