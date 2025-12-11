package com.example.myapplication.ui.officer;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.PhoneUtils; // Class tiện ích ta đã tạo
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.Date;
import java.util.Random;

public class OfficerCreateCustomerActivity extends AppCompatActivity {

    private EditText etEmail, etPassword, etName, etPhone, etInitialBalance;
    private ImageView imgIdCard, imgFace;
    private Button btnCreate;
    private ProgressBar progressBar;

    private Uri uriIdCard, uriFace;
    private boolean isSelectingIdCard = true;

    private FirebaseFirestore db;
    private FirebaseStorage storage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_create_customer);

        db = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();

        initViews();

        // 1. Chọn ảnh (Logic giống KycActivity)
        imgIdCard.setOnClickListener(v -> {
            isSelectingIdCard = true;
            pickImageLauncher.launch("image/*");
        });

        imgFace.setOnClickListener(v -> {
            isSelectingIdCard = false;
            pickImageLauncher.launch("image/*");
        });

        // 2. Bấm nút Tạo
        btnCreate.setOnClickListener(v -> handleCreateCustomer());
    }

    private void initViews() {
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etName = findViewById(R.id.etFullName);
        etPhone = findViewById(R.id.etPhone);
        etInitialBalance = findViewById(R.id.etInitialBalance);
        imgIdCard = findViewById(R.id.imgIdCard);
        imgFace = findViewById(R.id.imgFace);
        btnCreate = findViewById(R.id.btnCreateAccount);
        progressBar = findViewById(R.id.progressBar);
    }

    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    if (isSelectingIdCard) {
                        uriIdCard = uri;
                        imgIdCard.setImageURI(uri);
                    } else {
                        uriFace = uri;
                        imgFace.setImageURI(uri);
                    }
                }
            }
    );

    // --- BẮT ĐẦU QUY TRÌNH TẠO ---
    private void handleCreateCustomer() {
        String email = etEmail.getText().toString().trim();
        String pass = etPassword.getText().toString().trim();
        String name = etName.getText().toString().trim();
        String rawPhone = etPhone.getText().toString().trim();

        if (email.isEmpty() || pass.isEmpty() || name.isEmpty() || rawPhone.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đủ thông tin", Toast.LENGTH_SHORT).show();
            return;
        }
        if (uriIdCard == null || uriFace == null) {
            Toast.makeText(this, "Vui lòng chọn đủ 2 ảnh eKYC", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);

        // BƯỚC 1: TẠO AUTH TRƯỚC (Giống RegisterActivity)
        // Nhưng dùng 'SecondaryApp' để Officer không bị văng ra
        createAuthUser(email, pass, name, rawPhone);
    }

    private void createAuthUser(String email, String password, String name, String rawPhone) {
        // Tạo App phụ
        FirebaseOptions options = FirebaseApp.getInstance().getOptions();
        FirebaseApp secondaryApp;
        try {
            secondaryApp = FirebaseApp.getInstance("SecondaryApp");
        } catch (IllegalStateException e) {
            secondaryApp = FirebaseApp.initializeApp(this, options, "SecondaryApp");
        }

        FirebaseAuth secondaryAuth = FirebaseAuth.getInstance(secondaryApp);

        secondaryAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    // -> Đã có UID xịn từ Firebase
                    String newUid = authResult.getUser().getUid();

                    // -> Đăng xuất Auth phụ ngay (Dọn dẹp)
                    secondaryAuth.signOut();

                    // BƯỚC 2: UPLOAD ẢNH THEO UID (Giống KycActivity)
                    uploadImages(newUid, email, name, rawPhone);
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, "Lỗi tạo Auth: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void uploadImages(String uid, String email, String name, String rawPhone) {
        // Đường dẫn chuẩn: kyc/{UID}/... (Giống hệt KycActivity của bạn)
        String pathId = "kyc/" + uid + "/id_card.jpg";
        String pathFace = "kyc/" + uid + "/face.jpg";

        // Upload Ảnh 1
        uploadSingleImage(uriIdCard, pathId, urlId -> {
            // Upload Ảnh 2
            uploadSingleImage(uriFace, pathFace, urlFace -> {
                // BƯỚC 3: LƯU DATABASE (Giống RegisterActivity + Update Profile)
                saveToFirestore(uid, email, name, rawPhone, urlId, urlFace);
            });
        });
    }

    private void uploadSingleImage(Uri uri, String path, OnUploadListener listener) {
        StorageReference ref = storage.getReference().child(path);
        ref.putFile(uri)
                .addOnSuccessListener(taskSnapshot -> ref.getDownloadUrl().addOnSuccessListener(u -> listener.onSuccess(u.toString())))
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, "Lỗi upload ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void saveToFirestore(String uid, String email, String name, String rawPhone, String urlId, String urlFace) {
        // Chuẩn hóa số điện thoại (+84)
        String dbPhone = PhoneUtils.formatToDatabase(rawPhone);

        // Lấy số dư khởi tạo
        String balanceStr = etInitialBalance.getText().toString();
        double balance = balanceStr.isEmpty() ? 0 : Double.parseDouble(balanceStr);

        // 1. Tạo User (Kết hợp dữ liệu từ Register và KYC)
        User newUser = new User(uid, name, email, dbPhone, "customer", new Timestamp(new Date()));
        newUser.setKycStatus("verified"); // Nhân viên tạo -> Auto Verified
        newUser.setIdCardUrl(urlId);      // Link ảnh chuẩn từ bước 2
        newUser.setFaceUrl(urlFace);      // Link ảnh chuẩn từ bước 2
        newUser.setPin(null);             // Để null để khách tự tạo PIN sau

        // 2. Tạo Tài khoản ngân hàng (Giống RegisterActivity)
        String accountNumber = "10" + (10000000 + new Random().nextInt(90000000));
        Account newAccount = new Account(accountNumber, uid, "checking", balance);

        // 3. Ghi vào Firestore (Batch write cho an toàn)
        db.runBatch(batch -> {
            batch.set(db.collection("users").document(uid), newUser);
            batch.set(db.collection("accounts").document(accountNumber), newAccount);
        }).addOnSuccessListener(aVoid -> {
            setLoading(false);
            Toast.makeText(this, "Tạo khách hàng thành công!", Toast.LENGTH_SHORT).show();
            finish();
        }).addOnFailureListener(e -> {
            setLoading(false);
            Toast.makeText(this, "Lỗi lưu DB: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    private void setLoading(boolean isLoading) {
        progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        btnCreate.setEnabled(!isLoading);
    }

    interface OnUploadListener {
        void onSuccess(String url);
    }
}