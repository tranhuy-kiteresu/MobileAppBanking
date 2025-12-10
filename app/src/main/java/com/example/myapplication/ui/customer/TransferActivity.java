package com.example.myapplication.ui.customer;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class TransferActivity extends AppCompatActivity {

    private TextView tvSourceAccount, tvReceiverName;
    private EditText etReceiverAccount, etAmount, etContent;
    private Button btnCheckUser, btnConfirmTransfer;
    private Spinner spnBank;

    private FirebaseFirestore db;
    private String myAccountNumber, myUid;
    private double myBalance;
    private String receiverUid, receiverName;

    // Biến kiểm soát loại giao dịch
    private boolean isInternalTransfer = true;
    private String selectedBankName = "NOVA BANK";

    // Biến lưu mã PIN thật
    private String myRealPin = null;

    // Timer cho Smart OTP
    private CountDownTimer otpTimer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transfer);

        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            myUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            finish();
            return;
        }

        initViews();
        setupBankSpinner();

        loadMyAccountInfo();
        loadMyUserProfile();

        btnCheckUser.setOnClickListener(v -> checkReceiver());
        btnConfirmTransfer.setOnClickListener(v -> initiateTransferProcess());
    }

    private void initViews() {
        tvSourceAccount = findViewById(R.id.tvSourceAccount);
        tvReceiverName = findViewById(R.id.tvReceiverName);
        etReceiverAccount = findViewById(R.id.etReceiverAccount);
        etAmount = findViewById(R.id.etAmount);
        etContent = findViewById(R.id.etContent);
        btnCheckUser = findViewById(R.id.btnCheckUser);
        btnConfirmTransfer = findViewById(R.id.btnConfirmTransfer);
        spnBank = findViewById(R.id.spnBank);
    }

    private void loadMyUserProfile() {
        db.collection("users").document(myUid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        User user = documentSnapshot.toObject(User.class);
                        if (user != null) {
                            myRealPin = user.getPin();
                        }
                    }
                });
    }

    private void setupBankSpinner() {
        String[] banks = {"NOVA BANK (Nội bộ)", "Vietcombank", "Techcombank", "MB Bank", "ACB", "BIDV"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, banks);
        spnBank.setAdapter(adapter);

        spnBank.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedBankName = banks[position];
                if (position == 0) {
                    isInternalTransfer = true;
                    tvReceiverName.setText("");
                    btnCheckUser.setVisibility(View.VISIBLE);
                    btnConfirmTransfer.setEnabled(false);
                    etReceiverAccount.setHint("Nhập số tài khoản nội bộ");
                } else {
                    isInternalTransfer = false;
                    tvReceiverName.setText("Chuyển liên ngân hàng");
                    btnCheckUser.setVisibility(View.GONE);
                    btnConfirmTransfer.setEnabled(true);
                    etReceiverAccount.setHint("Nhập số tài khoản ngân hàng bạn");
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void loadMyAccountInfo() {
        db.collection("accounts")
                .whereEqualTo("ownerId", myUid)
                .whereEqualTo("type", "checking")
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        Account myAccount = snapshots.getDocuments().get(0).toObject(Account.class);
                        if (myAccount != null) {
                            myAccountNumber = myAccount.getAccountNumber();
                            myBalance = myAccount.getBalance();
                            tvSourceAccount.setText(String.format("Từ TK: %s (%.0f đ)", myAccountNumber, myBalance));
                        }
                    } else {
                        tvSourceAccount.setText("Lỗi: Không tìm thấy tài khoản nguồn");
                        btnCheckUser.setEnabled(false);
                    }
                });
    }

    private void checkReceiver() {
        if (!isInternalTransfer) return;

        String receiverAccNum = etReceiverAccount.getText().toString().trim();
        if (receiverAccNum.isEmpty()) { etReceiverAccount.setError("Nhập STK"); return; }
        if (receiverAccNum.equals(myAccountNumber)) { etReceiverAccount.setError("Trùng STK nguồn"); return; }

        db.collection("accounts").document(receiverAccNum).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        Account receiverAcc = documentSnapshot.toObject(Account.class);
                        if (receiverAcc != null) {
                            findReceiverName(receiverAcc.getOwnerId());
                        }
                    } else {
                        tvReceiverName.setText("Tài khoản không tồn tại!");
                        tvReceiverName.setTextColor(getColor(android.R.color.holo_red_dark));
                        btnConfirmTransfer.setEnabled(false);
                    }
                });
    }

    private void findReceiverName(String ownerId) {
        db.collection("users").document(ownerId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        User receiver = documentSnapshot.toObject(User.class);
                        if (receiver != null) {
                            receiverName = receiver.getFullName();
                            tvReceiverName.setText("Người nhận: " + receiverName);
                            tvReceiverName.setTextColor(getColor(android.R.color.holo_green_dark));
                            receiverUid = receiver.getUid();
                            btnConfirmTransfer.setEnabled(true);
                        }
                    }
                });
    }

    // =========================================================
    //               LOGIC SMART OTP (LIVE UPDATE)
    // =========================================================

    private void initiateTransferProcess() {
        String amountStr = etAmount.getText().toString().trim();
        if (amountStr.isEmpty()) { etAmount.setError("Nhập số tiền"); return; }

        double amount = Double.parseDouble(amountStr);
        if (amount > myBalance) {
            Toast.makeText(this, "Số dư không đủ!", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!isInternalTransfer && etReceiverAccount.getText().toString().isEmpty()) {
            etReceiverAccount.setError("Nhập số tài khoản");
            return;
        }

        if (myRealPin == null) {
            Toast.makeText(this, "Đang tải dữ liệu bảo mật, vui lòng thử lại!", Toast.LENGTH_SHORT).show();
            loadMyUserProfile();
            return;
        }

        showPinAuthDialog();
    }

    // Bước 1: Nhập PIN
    private void showPinAuthDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Xác thực chủ thẻ");
        builder.setMessage("Vui lòng nhập Mã PIN (6 số) để lấy Smart OTP.");
        builder.setCancelable(false);

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setMaxEms(6);
        builder.setView(input);

        builder.setPositiveButton("Xác nhận", null);
        builder.setNegativeButton("Hủy", (dialog, which) -> dialog.dismiss());

        AlertDialog dialog = builder.create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String inputPin = input.getText().toString().trim();
            if (inputPin.equals(myRealPin)) {
                dialog.dismiss();
                showLiveDigitalOtpDialog(); // <-- GỌI HÀM MỚI
            } else {
                input.setError("Sai mã PIN!");
            }
        });
    }

    // Bước 2: Smart OTP tự đổi sau 30s
    private void showLiveDigitalOtpDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Smart OTP");

        // Tạo layout chứa OTP và đồng hồ đếm ngược bằng code Java (đỡ phải tạo file xml mới)
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 10);
        layout.setGravity(Gravity.CENTER);

        // Text hiển thị OTP to rõ
        final TextView tvOtp = new TextView(this);
        tvOtp.setTextSize(32);
        tvOtp.setTypeface(null, Typeface.BOLD);
        tvOtp.setTextColor(Color.parseColor("#1565C0")); // Màu xanh đậm
        tvOtp.setGravity(Gravity.CENTER);
        layout.addView(tvOtp);

        // Text hiển thị đếm ngược nhỏ hơn ở dưới
        final TextView tvTimer = new TextView(this);
        tvTimer.setTextSize(14);
        tvTimer.setTextColor(Color.GRAY);
        tvTimer.setGravity(Gravity.CENTER);
        tvTimer.setPadding(0, 20, 0, 0);
        layout.addView(tvTimer);

        builder.setView(layout);

        // Nút xác nhận
        builder.setPositiveButton("XÁC NHẬN CHUYỂN TIỀN", (dialog, which) -> {
            stopTimer(); // Dừng timer
            processTransaction(); // Chuyển tiền
        });

        builder.setNegativeButton("Hủy", (dialog, which) -> {
            stopTimer(); // Dừng timer
            dialog.dismiss();
        });

        AlertDialog dialog = builder.create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();

        // Bắt đầu chu trình sinh mã
        startOtpCycle(tvOtp, tvTimer);

        // Đảm bảo khi tắt dialog thì timer cũng tắt
        dialog.setOnDismissListener(d -> stopTimer());
    }

    // Hàm quản lý vòng lặp OTP
    private void startOtpCycle(TextView tvOtp, TextView tvTimer) {
        // Sinh mã mới ngay lập tức
        String newOtp = String.format("%06d", new Random().nextInt(999999));
        tvOtp.setText(newOtp);

        // Hủy timer cũ nếu có
        if (otpTimer != null) {
            otpTimer.cancel();
        }

        // Tạo timer mới 30 giây
        otpTimer = new CountDownTimer(30000, 1000) {
            public void onTick(long millisUntilFinished) {
                tvTimer.setText("Mã sẽ thay đổi sau: " + millisUntilFinished / 1000 + "s");
            }

            public void onFinish() {
                // Hết 30s -> Gọi lại chính hàm này để sinh mã mới và đếm lại
                startOtpCycle(tvOtp, tvTimer);
            }
        }.start();
    }

    private void stopTimer() {
        if (otpTimer != null) {
            otpTimer.cancel();
            otpTimer = null;
        }
    }

    // =========================================================
    //               LOGIC XỬ LÝ GIAO DỊCH (GIỮ NGUYÊN)
    // =========================================================

    private void processTransaction() {
        if (isInternalTransfer) {
            performInternalTransaction();
        } else {
            performExternalTransaction();
        }
    }

    private void performInternalTransaction() {
        final DocumentReference senderRef = db.collection("accounts").document(myAccountNumber);
        final DocumentReference receiverRef = db.collection("accounts").document(etReceiverAccount.getText().toString());
        final double amount = Double.parseDouble(etAmount.getText().toString());
        final String content = etContent.getText().toString();

        db.runTransaction(transaction -> {
            Account senderAcc = transaction.get(senderRef).toObject(Account.class);
            Account receiverAcc = transaction.get(receiverRef).toObject(Account.class);

            if (senderAcc == null || receiverAcc == null) throw new FirebaseFirestoreException("Lỗi Data", FirebaseFirestoreException.Code.ABORTED);
            if (senderAcc.getBalance() < amount) throw new FirebaseFirestoreException("Hết tiền", FirebaseFirestoreException.Code.ABORTED);

            transaction.update(senderRef, "balance", senderAcc.getBalance() - amount);
            transaction.update(receiverRef, "balance", receiverAcc.getBalance() + amount);

            DocumentReference newTransRef = db.collection("transactions").document();
            Map<String, Object> transData = new HashMap<>();
            transData.put("senderId", myUid);
            transData.put("receiverId", receiverUid);
            transData.put("sourceAccount", myAccountNumber);
            transData.put("receiverAccount", receiverAcc.getAccountNumber());
            transData.put("receiverName", receiverName);
            transData.put("amount", amount);
            transData.put("content", content);
            transData.put("bankName", "NOVA BANK");
            transData.put("timestamp", new Timestamp(new Date()));
            transData.put("type", "transfer");

            transaction.set(newTransRef, transData);
            return null;
        }).addOnSuccessListener(o -> {
            Toast.makeText(this, "Chuyển nội bộ thành công!", Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void performExternalTransaction() {
        final DocumentReference senderRef = db.collection("accounts").document(myAccountNumber);
        final double amount = Double.parseDouble(etAmount.getText().toString());
        final String content = etContent.getText().toString();
        final String targetAccount = etReceiverAccount.getText().toString();

        db.runTransaction(transaction -> {
            Account senderAcc = transaction.get(senderRef).toObject(Account.class);
            if (senderAcc == null) throw new FirebaseFirestoreException("Lỗi Data", FirebaseFirestoreException.Code.ABORTED);
            if (senderAcc.getBalance() < amount) throw new FirebaseFirestoreException("Hết tiền", FirebaseFirestoreException.Code.ABORTED);

            transaction.update(senderRef, "balance", senderAcc.getBalance() - amount);

            DocumentReference newTransRef = db.collection("transactions").document();
            Map<String, Object> transData = new HashMap<>();
            transData.put("senderId", myUid);
            transData.put("receiverId", "EXTERNAL");
            transData.put("sourceAccount", myAccountNumber);
            transData.put("receiverAccount", targetAccount);
            transData.put("receiverName", "Người dùng " + selectedBankName);
            transData.put("amount", amount);
            transData.put("content", content);
            transData.put("bankName", selectedBankName);
            transData.put("timestamp", new Timestamp(new Date()));
            transData.put("type", "transfer_external");

            transaction.set(newTransRef, transData);
            return null;
        }).addOnSuccessListener(o -> {
            Toast.makeText(this, "Chuyển liên ngân hàng thành công!", Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        }).addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}