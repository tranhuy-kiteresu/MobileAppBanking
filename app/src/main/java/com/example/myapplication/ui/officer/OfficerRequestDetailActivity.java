package com.example.myapplication.ui.officer;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.Request;
import com.example.myapplication.model.Transaction;
import com.example.myapplication.utils.AdminLogHelper; // [MỚI] Import
import com.example.myapplication.utils.MoneyUtils;
import com.example.myapplication.utils.PhoneUtils;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class OfficerRequestDetailActivity extends AppCompatActivity {

    private TextView tvName, tvTime;
    private LinearLayout layoutContent, layoutActions;
    private Button btnApprove, btnReject, btnBack;

    private FirebaseFirestore db;
    private String requestId;
    private Request currentRequest;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_request_detail);

        db = FirebaseFirestore.getInstance();
        requestId = getIntent().getStringExtra("request_id");

        initViews();
        loadRequestData();
    }

    private void initViews() {
        tvName = findViewById(R.id.tvRequesterName);
        tvTime = findViewById(R.id.tvRequestTime);
        layoutContent = findViewById(R.id.layoutDynamicContent);
        layoutActions = findViewById(R.id.layoutActions);
        btnApprove = findViewById(R.id.btnApprove);
        btnReject = findViewById(R.id.btnReject);
        btnBack = findViewById(R.id.btnBack);

        btnApprove.setOnClickListener(v -> confirmAction(true));
        btnReject.setOnClickListener(v -> confirmAction(false));
        btnBack.setOnClickListener(v -> finish());
    }

    private void loadRequestData() {
        if (requestId == null) return;
        db.collection("requests").document(requestId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        currentRequest = documentSnapshot.toObject(Request.class);
                        displayData();
                    } else {
                        Toast.makeText(this, "Yêu cầu không tồn tại", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
    }

    private void displayData() {
        if (currentRequest == null) return;
        tvName.setText("Người gửi: " + (currentRequest.getUserName() != null ? currentRequest.getUserName() : "Khách hàng"));

        if (currentRequest.getUserPhone() != null) {
            addDetailRow("SĐT Liên hệ:", PhoneUtils.formatToDisplay(currentRequest.getUserPhone()));
        }

        if (currentRequest.getCreatedAt() != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault());
            tvTime.setText("Thời gian gửi: " + sdf.format(currentRequest.getCreatedAt().toDate()));
        }

        if (!"pending".equals(currentRequest.getStatus())) {
            layoutActions.setVisibility(View.GONE);
            btnBack.setVisibility(View.VISIBLE);
            addDetailRow("TRẠNG THÁI:", currentRequest.getStatus().toUpperCase());
        }

        Map<String, Object> data = currentRequest.getData();
        if (data == null) return;

        if ("LOAN_CREATE".equals(currentRequest.getType())) {
            addDetailRow("LOẠI YÊU CẦU:", "VAY VỐN NGÂN HÀNG");
            addDetailRow("Số tiền vay:", MoneyUtils.formatVND(Double.parseDouble(String.valueOf(data.get("amount")))));
            addDetailRow("Kỳ hạn:", data.get("term") + " tháng");
            addDetailRow("Lãi suất:", (Double.parseDouble(String.valueOf(data.get("interestRate"))) * 100) + "% / năm");
            addDetailRow("Trả mỗi kỳ:", MoneyUtils.formatVND(Double.parseDouble(String.valueOf(data.get("periodicPayment")))));

        } else if ("PROFILE_UPDATE".equals(currentRequest.getType())) {
            addDetailRow("LOẠI YÊU CẦU:", "CẬP NHẬT HỒ SƠ");
            for (Map.Entry<String, Object> entry : data.entrySet()) {
                String key = entry.getKey();
                String value = String.valueOf(entry.getValue());
                switch (key) {
                    case "phoneNumber": addDetailRow("➤ SĐT Mới:", PhoneUtils.formatToDisplay(value)); break;
                    case "permanentAddress": addDetailRow("➤ Hộ khẩu TT Mới:", value); break;
                    case "currentAddress": addDetailRow("➤ Chỗ ở Mới:", value); break;
                    case "jobTitle": addDetailRow("➤ Nghề nghiệp Mới:", value); break;
                    case "monthlyIncome":
                        try {
                            String money = MoneyUtils.formatVND(Double.parseDouble(value));
                            addDetailRow("➤ Thu nhập Mới:", money);
                        } catch (Exception e) {
                            addDetailRow("➤ Thu nhập Mới:", value);
                        }
                        break;
                    default: break;
                }
            }
        }
    }

    private void addDetailRow(String label, String value) {
        TextView tv = new TextView(this);
        tv.setText(label + " " + value);
        tv.setTextSize(16);
        tv.setPadding(0, 10, 0, 10);
        tv.setSingleLine(false);
        layoutContent.addView(tv);
    }

    private void confirmAction(boolean isApprove) {
        new AlertDialog.Builder(this)
                .setTitle("Xác nhận")
                .setMessage(isApprove ? "Bạn chắc chắn muốn DUYỆT yêu cầu này?" : "Bạn muốn TỪ CHỐI yêu cầu này?")
                .setPositiveButton("Đồng ý", (dialog, which) -> {
                    if (isApprove) processApproval();
                    else processRejection();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void processApproval() {
        if ("LOAN_CREATE".equals(currentRequest.getType())) {
            approveLoan();
        } else if ("PROFILE_UPDATE".equals(currentRequest.getType())) {
            approveProfileUpdate();
        }
    }

    private void approveLoan() {
        Map<String, Object> data = currentRequest.getData();
        double amount = Double.parseDouble(String.valueOf(data.get("amount")));
        int term = Integer.parseInt(String.valueOf(data.get("term")));
        double interest = Double.parseDouble(String.valueOf(data.get("interestRate")));
        double payment = Double.parseDouble(String.valueOf(data.get("periodicPayment")));
        String scheduleType = String.valueOf(data.get("scheduleType"));
        String disbursementAccountNum = String.valueOf(data.get("disbursementAccount"));

        Timestamp now = Timestamp.now();
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.MONTH, term);
        Timestamp maturityDate = new Timestamp(cal.getTime());
        String loanAccNum = "30" + (10000000 + new Random().nextInt(90000000));

        Account loanAccount = new Account(
                loanAccNum, currentRequest.getUserId(), "mortgage",
                amount, interest, payment, term, maturityDate, scheduleType, now
        );

        String transId = String.valueOf(System.currentTimeMillis());
        Transaction trans = new Transaction(
                transId, "BANK_LOAN", disbursementAccountNum, amount,
                "Giải ngân khoản vay theo yêu cầu " + requestId.substring(0,5),
                now, "loan_disbursement"
        );
        trans.setSenderId("SYSTEM_BANK");
        trans.setReceiverId(currentRequest.getUserId());

        db.runBatch(batch -> {
            batch.set(db.collection("accounts").document(loanAccNum), loanAccount);
            batch.update(db.collection("requests").document(requestId), "status", "approved");
            batch.update(db.collection("requests").document(requestId), "processedAt", now);
            batch.set(db.collection("transactions").document(transId), trans);

        }).addOnSuccessListener(aVoid -> {
            db.collection("accounts").document(disbursementAccountNum)
                    .get().addOnSuccessListener(snap -> {
                        if (snap.exists()) {
                            double currentBal = snap.getDouble("balance");
                            snap.getReference().update("balance", currentBal + amount);
                        }
                    });

            // [MỚI] GHI LOG DUYỆT VAY
            AdminLogHelper.saveLog(
                    "LOAN_APPROVE",
                    currentRequest.getUserId(),
                    "Duyệt vay online",
                    "Số tiền: " + MoneyUtils.formatVND(amount) + " - Kỳ hạn: " + term + " tháng"
            );

            Toast.makeText(this, "Đã duyệt giải ngân thành công!", Toast.LENGTH_LONG).show();
            finish();
        }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void approveProfileUpdate() {
        Map<String, Object> changes = currentRequest.getData();

        db.runBatch(batch -> {
            batch.update(db.collection("users").document(currentRequest.getUserId()), changes);
            batch.update(db.collection("requests").document(requestId), "status", "approved");
            batch.update(db.collection("requests").document(requestId), "processedAt", Timestamp.now());

        }).addOnSuccessListener(aVoid -> {
            // [MỚI] GHI LOG SỬA HỒ SƠ
            AdminLogHelper.saveLog(
                    "PROFILE_UPDATE_APPROVE",
                    currentRequest.getUserId(),
                    "Duyệt yêu cầu cập nhật hồ sơ",
                    "Các trường thay đổi: " + changes.keySet().toString()
            );

            Toast.makeText(this, "Đã cập nhật hồ sơ khách hàng!", Toast.LENGTH_LONG).show();
            finish();
        }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void processRejection() {
        db.collection("requests").document(requestId)
                .update("status", "rejected", "processedAt", Timestamp.now())
                .addOnSuccessListener(aVoid -> {
                    // [MỚI] GHI LOG TỪ CHỐI
                    AdminLogHelper.saveLog(
                            "REQUEST_REJECT",
                            currentRequest.getUserId(),
                            "Từ chối yêu cầu " + currentRequest.getType(),
                            "Request ID: " + requestId
                    );

                    Toast.makeText(this, "Đã từ chối yêu cầu.", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }
}