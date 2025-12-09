package com.example.myapplication.ui.customer;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.google.firebase.FirebaseException;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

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

    private String mVerificationId;
    @SuppressWarnings("FieldCanBeLocal")
    private PhoneAuthProvider.ForceResendingToken mResendToken;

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
        setupBankSpinner(); // Cài đặt danh sách ngân hàng
        loadMyAccountInfo();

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

    private void setupBankSpinner() {
        String[] banks = {"NOVA BANK (Nội bộ)", "Vietcombank", "Techcombank", "MB Bank", "ACB", "BIDV"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, banks);
        spnBank.setAdapter(adapter);

        spnBank.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedBankName = banks[position];
                if (position == 0) {
                    // Chuyển nội bộ
                    isInternalTransfer = true;
                    tvReceiverName.setText("");
                    btnCheckUser.setVisibility(View.VISIBLE);
                    btnConfirmTransfer.setEnabled(false); // Phải check user trước
                    etReceiverAccount.setHint("Nhập số tài khoản nội bộ");
                } else {
                    // Chuyển liên ngân hàng
                    isInternalTransfer = false;
                    tvReceiverName.setText("Chuyển liên ngân hàng");
                    btnCheckUser.setVisibility(View.GONE);
                    btnConfirmTransfer.setEnabled(true); // Cho phép chuyển luôn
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
        if (!isInternalTransfer) return; // Chỉ check nếu là nội bộ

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

    // --- OTP LOGIC ---
    private String formatPhoneNumber(String phone) {
        phone = phone.trim().replaceAll("[\\s-]", "");
        if (phone.startsWith("0")) return "+84" + phone.substring(1);
        if (phone.startsWith("84")) return "+" + phone;
        if (!phone.startsWith("+")) return "+84" + phone;
        return phone;
    }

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

        db.collection("users").document(myUid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    User me = documentSnapshot.toObject(User.class);
                    if (me != null && me.getPhoneNumber() != null) {
                        showConfirmOtpDialog(me.getPhoneNumber());
                    } else {
                        Toast.makeText(this, "Lỗi: User chưa có SĐT", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showConfirmOtpDialog(String phoneNumber) {
        new AlertDialog.Builder(this)
                .setTitle("Xác thực")
                .setMessage("Mã OTP sẽ gửi về: " + phoneNumber)
                .setPositiveButton("Gửi mã", (dialog, which) -> sendVerificationCode(formatPhoneNumber(phoneNumber)))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void sendVerificationCode(String phoneNumber) {
        PhoneAuthOptions options = PhoneAuthOptions.newBuilder(FirebaseAuth.getInstance())
                .setPhoneNumber(phoneNumber)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(this)
                .setCallbacks(mCallbacks)
                .build();
        PhoneAuthProvider.verifyPhoneNumber(options);
        Toast.makeText(this, "Đang gửi OTP...", Toast.LENGTH_SHORT).show();
    }

    private final PhoneAuthProvider.OnVerificationStateChangedCallbacks mCallbacks = new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        @Override public void onVerificationCompleted(@NonNull PhoneAuthCredential credential) {}

        @Override public void onVerificationFailed(@NonNull FirebaseException e) {
            Toast.makeText(TransferActivity.this, "Lỗi OTP: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }

        @Override public void onCodeSent(@NonNull String verificationId, @NonNull PhoneAuthProvider.ForceResendingToken token) {
            mVerificationId = verificationId;
            mResendToken = token;
            showInputOtpDialog();
        }
    };

    private void showInputOtpDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_otp, null);
        builder.setView(view);
        builder.setCancelable(false);
        AlertDialog dialog = builder.create();

        EditText etOtpCode = view.findViewById(R.id.etOtpCode);
        Button btnConfirm = view.findViewById(R.id.btnConfirmOtp);

        btnConfirm.setOnClickListener(v -> {
            String code = etOtpCode.getText().toString().trim();
            if (code.length() == 6) verifyCode(code, dialog);
        });

        dialog.show();
    }

    // --- FIX QUAN TRỌNG: SỬA HÀM VERIFY CODE ---
    private void verifyCode(String code, AlertDialog dialog) {
        PhoneAuthCredential credential = PhoneAuthProvider.getCredential(mVerificationId, code);
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, "Lỗi: Chưa đăng nhập!", Toast.LENGTH_SHORT).show();
            return;
        }

        // Cố gắng liên kết số điện thoại vào tài khoản
        currentUser.linkWithCredential(credential)
                .addOnSuccessListener(authResult -> {
                    // TRƯỜNG HỢP 1: Chưa liên kết bao giờ -> Liên kết thành công
                    dialog.dismiss();
                    Toast.makeText(this, "Xác thực thành công!", Toast.LENGTH_SHORT).show();
                    processTransaction();
                })
                .addOnFailureListener(e -> {
                    // TRƯỜNG HỢP 2: Đã liên kết rồi (Lỗi bạn đang gặp)
                    // Firebase báo lỗi này nghĩa là OTP đúng, nhưng SĐT đã có trong tài khoản rồi
                    String errorMsg = e.getMessage();
                    if (e instanceof FirebaseAuthUserCollisionException ||
                            (errorMsg != null && errorMsg.contains("already been linked"))) {

                        // Coi như thành công -> Cho phép chuyển tiền
                        dialog.dismiss();
                        processTransaction();
                    } else {
                        // TRƯỜNG HỢP 3: Lỗi thật (Sai OTP, mất mạng...)
                        Toast.makeText(this, "Lỗi xác thực: " + errorMsg, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void processTransaction() {
        if (isInternalTransfer) {
            performInternalTransaction();
        } else {
            performExternalTransaction();
        }
    }
    // ---------------------------------------------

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
            transData.put("senderId", myUid); // <-- LƯU Ý: UID này giờ sẽ KHỚP với Auth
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
            transData.put("senderId", myUid); // <-- UID khớp Auth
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