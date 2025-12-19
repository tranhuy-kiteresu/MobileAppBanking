package com.example.myapplication.ui.officer;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.utils.AdminLogHelper; // [MỚI] Import
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Map;

public class OfficerManageRatesActivity extends AppCompatActivity {

    private EditText etSavings3M, etSavings6M, etSavings12M;
    private EditText etLoanRate;
    private Button btnSave, btnBack;

    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_manage_rates);

        db = FirebaseFirestore.getInstance();

        initViews();
        loadAllRates();

        btnSave.setOnClickListener(v -> saveAllRates());
        btnBack.setOnClickListener(v -> finish());
    }

    private void initViews() {
        etSavings3M = findViewById(R.id.etSavings3M);
        etSavings6M = findViewById(R.id.etSavings6M);
        etSavings12M = findViewById(R.id.etSavings12M);
        etLoanRate = findViewById(R.id.etLoanRate);

        btnSave = findViewById(R.id.btnSaveRates);
        btnBack = findViewById(R.id.btnBackRates);
    }

    private void loadAllRates() {
        db.collection("system_config").document("savings_rates").get()
                .addOnSuccessListener(d -> {
                    if (d.exists()) {
                        if (d.contains("term_3_months"))
                            etSavings3M.setText(String.valueOf(d.getDouble("term_3_months")));
                        if (d.contains("term_6_months"))
                            etSavings6M.setText(String.valueOf(d.getDouble("term_6_months")));
                        if (d.contains("term_12_months"))
                            etSavings12M.setText(String.valueOf(d.getDouble("term_12_months")));
                    }
                });

        db.collection("system_config").document("loan_rates").get()
                .addOnSuccessListener(d -> {
                    if (d.exists() && d.contains("current_rate")) {
                        etLoanRate.setText(String.valueOf(d.getDouble("current_rate")));
                    } else {
                        etLoanRate.setText("12.0");
                    }
                });
    }

    private void saveAllRates() {
        String s3 = etSavings3M.getText().toString().trim();
        String s6 = etSavings6M.getText().toString().trim();
        String s12 = etSavings12M.getText().toString().trim();
        String sLoan = etLoanRate.getText().toString().trim();

        if (s3.isEmpty() || s6.isEmpty() || s12.isEmpty() || sLoan.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ các trường!", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            Map<String, Object> savingsMap = new HashMap<>();
            savingsMap.put("term_3_months", Double.parseDouble(s3));
            savingsMap.put("term_6_months", Double.parseDouble(s6));
            savingsMap.put("term_12_months", Double.parseDouble(s12));

            Map<String, Object> loanMap = new HashMap<>();
            loanMap.put("current_rate", Double.parseDouble(sLoan));

            WriteBatch batch = db.batch();
            batch.set(db.collection("system_config").document("savings_rates"), savingsMap);
            batch.set(db.collection("system_config").document("loan_rates"), loanMap);

            batch.commit().addOnSuccessListener(v -> {
                // [MỚI] GHI LOG CẬP NHẬT LÃI SUẤT
                String detailLog = "TK 3T: " + s3 + "%, 6T: " + s6 + "%, 12T: " + s12 + "% | Vay: " + sLoan + "%";
                AdminLogHelper.saveLog(
                        "UPDATE_RATE",
                        "SYSTEM",
                        "Cập nhật lãi suất hệ thống",
                        detailLog
                );

                Toast.makeText(this, "Cập nhật thành công!", Toast.LENGTH_SHORT).show();
                finish();
            }).addOnFailureListener(e -> {
                Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });

        } catch (NumberFormatException e) {
            Toast.makeText(this, "Vui lòng nhập đúng định dạng số!", Toast.LENGTH_SHORT).show();
        }
    }
}