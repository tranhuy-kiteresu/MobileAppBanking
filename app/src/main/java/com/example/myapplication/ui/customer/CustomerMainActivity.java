package com.example.myapplication.ui.customer;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.adapter.AccountAdapter;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.auth.LoginActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class CustomerMainActivity extends AppCompatActivity {

    private static final int TRANSFER_REQUEST_CODE = 101;
    private TextView tvWelcome;
    private RecyclerView rvAccounts;
    private Button btnLogout, btnOpenTransfer, btnHistory, btnDeposit;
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

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        accountList = new ArrayList<>();

        tvWelcome = findViewById(R.id.tvWelcome);
        rvAccounts = findViewById(R.id.rvAccounts);
        btnLogout = findViewById(R.id.btnLogout);
        btnOpenTransfer = findViewById(R.id.btnOpenTransfer);
        btnHistory = findViewById(R.id.btnHistory);
        btnDeposit = findViewById(R.id.btnDeposit); // Nút nạp tiền
        progressBar = findViewById(R.id.progressBar);

        rvAccounts.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AccountAdapter(accountList);
        rvAccounts.setAdapter(adapter);

        // --- CHECK PIN & LOAD INFO ---
        checkAndLoadUserProfile();

        btnOpenTransfer.setOnClickListener(v -> {
            Intent intent = new Intent(this, TransferActivity.class);
            startActivityForResult(intent, TRANSFER_REQUEST_CODE);
        });

        if (btnDeposit != null) {
            btnDeposit.setOnClickListener(v -> startActivity(new Intent(this, DepositActivity.class)));
        }

        btnHistory.setOnClickListener(v -> startActivity(new Intent(this, HistoryActivity.class)));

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
        startListeningToAccounts();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (accountListener != null) accountListener.remove();
    }

    // Logic kiểm tra User Profile
    private void checkAndLoadUserProfile() {
        if (mAuth.getCurrentUser() == null) return;
        String uid = mAuth.getCurrentUser().getUid();

        db.collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        User user = documentSnapshot.toObject(User.class);
                        if (user != null) {
                            tvWelcome.setText("Xin chào, " + user.getFullName());

                            // NẾU CHƯA CÓ PIN -> HIỆN DIALOG TẠO PIN NGAY
                            if (user.getPin() == null || user.getPin().isEmpty()) {
                                showCreatePinDialog(uid);
                            }
                        }
                    }
                });
    }

    private void showCreatePinDialog(String uid) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Thiết lập mã PIN giao dịch");
        builder.setMessage("Lần đầu đăng nhập, vui lòng tạo mã PIN 6 số để bảo vệ tài sản.");
        builder.setCancelable(false); // Không cho tắt

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setMaxEms(6);
        builder.setView(input);

        builder.setPositiveButton("XÁC NHẬN", null); // Set null để override nút bấm
        AlertDialog dialog = builder.create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String newPin = input.getText().toString().trim();
            if (newPin.length() != 6) {
                input.setError("Mã PIN phải đủ 6 số");
            } else {
                savePinToFirestore(uid, newPin, dialog);
            }
        });
    }

    private void savePinToFirestore(String uid, String newPin, AlertDialog dialog) {
        db.collection("users").document(uid)
                .update("pin", newPin)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Tạo PIN thành công!", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void startListeningToAccounts() {
        if (mAuth.getCurrentUser() == null) return;
        String uid = mAuth.getCurrentUser().getUid();
        progressBar.setVisibility(View.VISIBLE);

        accountListener = db.collection("accounts")
                .whereEqualTo("ownerId", uid)
                .addSnapshotListener((value, error) -> {
                    progressBar.setVisibility(View.GONE);
                    if (value != null) {
                        accountList.clear();
                        for (QueryDocumentSnapshot doc : value) {
                            accountList.add(doc.toObject(Account.class));
                        }
                        adapter.notifyDataSetChanged();
                    }
                });
    }
}