package com.example.myapplication.ui.customer;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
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
import com.example.myapplication.model.Bill;
import com.example.myapplication.utils.MoneyUtils;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class ServicePaymentActivity extends AppCompatActivity {

    // --- Khai báo Views ---
    private Spinner spnServiceType, spnProvider;
    private EditText etCustomerCode;
    private Button btnCheckBill, btnConfirmPay;
    private LinearLayout layoutBillResult;
    private TextView tvCustomerName, tvBillAmount;

    // --- Firebase & Data ---
    private FirebaseFirestore db;
    private String uid;
    private Account checkingAccount;
    private Bill foundBill; // Lưu hóa đơn tìm được

    // Biến lưu lựa chọn từ Spinner
    private String selectedService = "";
    private String selectedProvider = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_service_payment);

        // 1. Khởi tạo Firebase
        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            Toast.makeText(this, "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // 2. Ánh xạ View
        initViews();

        // 3. Cấu hình Spinner (Loại dịch vụ & Nhà cung cấp)
        setupSpinners();

        // 4. Tải thông tin tài khoản thanh toán (Checking Account)
        loadCheckingAccount();

        // 5. Sự kiện bấm nút
        btnCheckBill.setOnClickListener(v -> handleCheckBill());
        btnConfirmPay.setOnClickListener(v -> processPayment());
    }

    private void initViews() {
        spnServiceType = findViewById(R.id.spnServiceType);
        spnProvider = findViewById(R.id.spnProvider);
        etCustomerCode = findViewById(R.id.etCustomerCode);
        btnCheckBill = findViewById(R.id.btnCheckBill);
        btnConfirmPay = findViewById(R.id.btnConfirmPay);
        layoutBillResult = findViewById(R.id.layoutBillResult);
        tvCustomerName = findViewById(R.id.tvCustomerName);
        tvBillAmount = findViewById(R.id.tvBillAmount);
    }

    private void setupSpinners() {
        // Danh sách loại dịch vụ
        String[] services = {"Điện lực (EVN)", "Nước sạch", "Internet / TV", "Vé máy bay", "Vé xem phim"};
        ArrayAdapter<String> adapterService = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, services);
        spnServiceType.setAdapter(adapterService);

        // Xử lý sự kiện khi chọn Loại dịch vụ -> Cập nhật Nhà cung cấp tương ứng
        spnServiceType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedService = services[position];
                updateProviderSpinner(position);
                // Ẩn kết quả tìm kiếm cũ khi đổi dịch vụ
                layoutBillResult.setVisibility(View.GONE);
                foundBill = null;
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });
    }

    private void updateProviderSpinner(int servicePos) {
        String[] providers;
        switch (servicePos) {
            case 0: // Điện
                providers = new String[]{"EVN TP.HCM", "EVN Hà Nội", "EVN Miền Nam"};
                break;
            case 1: // Nước
                providers = new String[]{"Cấp nước Chợ Lớn", "Cấp nước Gia Định", "Sawaco"};
                break;
            case 2: // Net
                providers = new String[]{"Viettel Telecom", "FPT Telecom", "VNPT"};
                break;
            case 3: // Vé máy bay
                providers = new String[]{"Vietnam Airlines", "Vietjet Air", "Bamboo Airways"};
                break;
            default: // Phim
                providers = new String[]{"CGV Cinema", "Galaxy Cinema", "Lotte Cinema"};
                break;
        }

        ArrayAdapter<String> adapterProvider = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, providers);
        spnProvider.setAdapter(adapterProvider);

        spnProvider.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedProvider = providers[position];
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });
    }

    private void loadCheckingAccount() {
        // Lấy tài khoản checking để trả tiền
        db.collection("accounts")
                .whereEqualTo("ownerId", uid)
                .whereEqualTo("type", "checking")
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (!snapshots.isEmpty()) {
                        checkingAccount = snapshots.getDocuments().get(0).toObject(Account.class);
                    } else {
                        Toast.makeText(this, "Lỗi: Không tìm thấy tài khoản thanh toán", Toast.LENGTH_SHORT).show();
                        btnCheckBill.setEnabled(false);
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi tải tài khoản: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    // =================================================================================
    // LOGIC 1: TRA CỨU HÓA ĐƠN TỪ FIREBASE (Collection "bills")
    // =================================================================================
    private void handleCheckBill() {
        String code = etCustomerCode.getText().toString().trim();
        if (code.isEmpty()) {
            etCustomerCode.setError("Vui lòng nhập Mã KH / Mã đặt chỗ");
            return;
        }

        // UI Loading
        btnCheckBill.setText("Đang tìm kiếm...");
        btnCheckBill.setEnabled(false);
        layoutBillResult.setVisibility(View.GONE);
        foundBill = null;

        // Query trực tiếp theo Document ID (billCode)
        db.collection("bills").document(code).get()
                .addOnSuccessListener(documentSnapshot -> {
                    btnCheckBill.setEnabled(true);
                    btnCheckBill.setText("TRA CỨU HÓA ĐƠN");

                    boolean isValidBill = false;

                    if (documentSnapshot.exists()) {
                        foundBill = documentSnapshot.toObject(Bill.class);

                        if (foundBill != null) {
                            // Lấy thông tin đang chọn trên màn hình
                            String currentService = selectedService;
                            String currentProvider = selectedProvider;

                            // Kiểm tra 3 điều kiện:
                            // 1. Phải đúng Nhà cung cấp
                            // 2. Phải đúng Loại dịch vụ
                            // 3. Trạng thái phải chưa thanh toán ("unpaid")
                            boolean isProviderMatch = foundBill.getProvider().equals(currentProvider);
                            boolean isServiceMatch = foundBill.getServiceType().equals(currentService);
                            boolean isUnpaid = !"paid".equals(foundBill.getStatus());

                            if (isProviderMatch && isServiceMatch && isUnpaid) {
                                isValidBill = true;
                            }
                        }
                    }

                    // --- XỬ LÝ KẾT QUẢ ---
                    if (isValidBill) {
                        // Tìm thấy và Hợp lệ -> Hiển thị thông tin
                        layoutBillResult.setVisibility(View.VISIBLE);
                        tvCustomerName.setText("Khách hàng: " + foundBill.getCustomerName());
                        tvBillAmount.setText(MoneyUtils.formatVND(foundBill.getAmount()));

                        btnConfirmPay.setEnabled(true);
                        btnConfirmPay.setText("XÁC NHẬN THANH TOÁN");
                        btnConfirmPay.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#4CAF50"))); // Màu xanh
                    } else {
                        // Không tìm thấy HOẶC Sai nhà cung cấp HOẶC Đã thanh toán -> Báo lỗi chung
                        foundBill = null; // Reset biến tạm
                        layoutBillResult.setVisibility(View.GONE);
                        Toast.makeText(this, "Mã khách hàng không tồn tại hoặc đã hết nợ cước. Xin quý khách vui lòng kiểm tra lại", Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(e -> {
                    btnCheckBill.setEnabled(true);
                    btnCheckBill.setText("TRA CỨU HÓA ĐƠN");
                    Toast.makeText(this, "Lỗi kết nối: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    // =================================================================================
    // LOGIC 2: THANH TOÁN (Trừ tiền + Update trạng thái Bill + Lưu lịch sử)
    // =================================================================================
    private void processPayment() {
        if (checkingAccount == null) {
            Toast.makeText(this, "Đang tải thông tin tài khoản...", Toast.LENGTH_SHORT).show();
            return;
        }
        if (foundBill == null) return;

        // 1. Kiểm tra số dư
        if (checkingAccount.getBalance() < foundBill.getAmount()) {
            Toast.makeText(this, "Số dư tài khoản không đủ!", Toast.LENGTH_SHORT).show();
            return;
        }

        btnConfirmPay.setEnabled(false);
        btnConfirmPay.setText("Đang xử lý...");

        // Chuẩn bị tham chiếu
        DocumentReference accRef = db.collection("accounts").document(checkingAccount.getAccountNumber());
        DocumentReference billRef = db.collection("bills").document(foundBill.getBillCode());
        String transId = String.valueOf(System.currentTimeMillis());

        // CHẠY TRANSACTION (Đảm bảo an toàn dữ liệu)
        db.runTransaction(transaction -> {
            // A. Đọc dữ liệu mới nhất
            Account accSnapshot = transaction.get(accRef).toObject(Account.class);
            Bill billSnapshot = transaction.get(billRef).toObject(Bill.class);

            if (accSnapshot == null || billSnapshot == null) {
                throw new FirebaseFirestoreException("Dữ liệu không tồn tại", FirebaseFirestoreException.Code.ABORTED);
            }

            // B. Kiểm tra lại lần cuối trong transaction
            if ("paid".equals(billSnapshot.getStatus())) {
                throw new FirebaseFirestoreException("Hóa đơn đã được thanh toán bởi người khác/thiết bị khác!", FirebaseFirestoreException.Code.ABORTED);
            }
            if (accSnapshot.getBalance() < billSnapshot.getAmount()) {
                throw new FirebaseFirestoreException("Số dư không đủ", FirebaseFirestoreException.Code.ABORTED);
            }

            // C. Thực hiện trừ tiền
            double newBalance = accSnapshot.getBalance() - billSnapshot.getAmount();
            transaction.update(accRef, "balance", newBalance);

            // D. Cập nhật trạng thái hóa đơn -> PAID
            transaction.update(billRef, "status", "paid");

            // [SỬA ĐỔI] Nội dung thanh toán hóa đơn
            String serviceName = billSnapshot.getServiceType().toUpperCase(); // VD: DIEN LUC (EVN)
            String billCode = billSnapshot.getBillCode();
            String desc = "THANH TOAN " + serviceName + " - MA KH " + billCode;

            // E. Tạo lịch sử giao dịch
            DocumentReference transRef = db.collection("transactions").document(transId);
            Map<String, Object> transData = new HashMap<>();
            transData.put("transactionId", transId);
            transData.put("senderId", uid);
            transData.put("receiverId", "PROVIDER_" + billSnapshot.getProvider());
            transData.put("sourceAccount", checkingAccount.getAccountNumber());
            transData.put("receiverAccount", "BILL_COLLECTION");
            transData.put("receiverName", billSnapshot.getProvider()); // VD: EVN TP.HCM
            transData.put("amount", billSnapshot.getAmount());
            transData.put("content", desc); // Nội dung chuyên nghiệp
            transData.put("bankName", "UTILITY_PAYMENT");
            transData.put("timestamp", new Timestamp(new Date()));
            transData.put("type", "payment_utility");

            transaction.set(transRef, transData);

            return null; // Transaction thành công

        }).addOnSuccessListener(result -> {
            // Cập nhật lại số dư local để hiển thị nếu back lại
            checkingAccount.setBalance(checkingAccount.getBalance() - foundBill.getAmount());

            // Chuyển sang màn hình Hóa đơn (Invoice)
            Intent intent = new Intent(ServicePaymentActivity.this, InvoiceActivity.class);
            intent.putExtra("AMOUNT", foundBill.getAmount());
            intent.putExtra("SOURCE", checkingAccount.getAccountNumber());
            intent.putExtra("RECEIVER", foundBill.getProvider());
            intent.putExtra("CONTENT", "Thanh toán " + foundBill.getServiceType() + " - Mã: " + foundBill.getBillCode());
            intent.putExtra("TIME", System.currentTimeMillis());
            intent.putExtra("TRANS_ID", transId);

            startActivity(intent);
            finish();

        }).addOnFailureListener(e -> {
            btnConfirmPay.setEnabled(true);
            btnConfirmPay.setText("XÁC NHẬN THANH TOÁN");
            String errorMsg = e.getMessage();
            if (errorMsg != null && errorMsg.contains("Hóa đơn đã được thanh toán")) {
                Toast.makeText(this, "Giao dịch thất bại: Hóa đơn này đã được thanh toán!", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Lỗi hệ thống: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}