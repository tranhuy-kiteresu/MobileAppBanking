package com.example.myapplication.ui.officer;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.Account;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.PhoneUtils;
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

    // Các trường cũ
    private EditText etEmail, etPassword, etName, etPhone, etInitialBalance;
    private ImageView imgIdCard, imgFace;
    private Button btnCreate;
    private ProgressBar progressBar;

    // [MỚI] Các trường bổ sung
    private EditText etDob, etIdentityNumber, etPermanentAddress, etCurrentAddress, etJobTitle, etMonthlyIncome;
    private RadioGroup rgGender;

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

        imgIdCard.setOnClickListener(v -> {
            isSelectingIdCard = true;
            pickImageLauncher.launch("image/*");
        });

        imgFace.setOnClickListener(v -> {
            isSelectingIdCard = false;
            pickImageLauncher.launch("image/*");
        });

        btnCreate.setOnClickListener(v -> handleCreateCustomer());
    }

    private void initViews() {
        // Ánh xạ cũ
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etName = findViewById(R.id.etFullName);
        etPhone = findViewById(R.id.etPhone);
        etInitialBalance = findViewById(R.id.etInitialBalance);
        imgIdCard = findViewById(R.id.imgIdCard);
        imgFace = findViewById(R.id.imgFace);
        btnCreate = findViewById(R.id.btnCreateAccount);
        progressBar = findViewById(R.id.progressBar);

        // [MỚI] Ánh xạ trường mới
        rgGender = findViewById(R.id.rgGender);
        etDob = findViewById(R.id.etDob);
        etIdentityNumber = findViewById(R.id.etIdentityNumber);
        etPermanentAddress = findViewById(R.id.etPermanentAddress);
        etCurrentAddress = findViewById(R.id.etCurrentAddress);
        etJobTitle = findViewById(R.id.etJobTitle);
        etMonthlyIncome = findViewById(R.id.etMonthlyIncome);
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

    private void handleCreateCustomer() {
        // 1. Lấy dữ liệu cơ bản
        String email = etEmail.getText().toString().trim();
        String pass = etPassword.getText().toString().trim();
        String name = etName.getText().toString().trim();
        String rawPhone = etPhone.getText().toString().trim();

        // 2. Lấy dữ liệu mới
        String dob = etDob.getText().toString().trim();
        String identityNum = etIdentityNumber.getText().toString().trim();
        String permAddress = etPermanentAddress.getText().toString().trim();
        String currAddress = etCurrentAddress.getText().toString().trim();
        String job = etJobTitle.getText().toString().trim();
        String incomeStr = etMonthlyIncome.getText().toString().trim();

        // Lấy giới tính
        String gender = "Khác";
        int selectedGenderId = rgGender.getCheckedRadioButtonId();
        if (selectedGenderId == R.id.rbMale) gender = "Nam";
        else if (selectedGenderId == R.id.rbFemale) gender = "Nữ";

        // 3. Validation
        if (email.isEmpty() || pass.isEmpty() || name.isEmpty() || rawPhone.isEmpty() ||
                dob.isEmpty() || identityNum.isEmpty() || permAddress.isEmpty() || currAddress.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ thông tin bắt buộc", Toast.LENGTH_SHORT).show();
            return;
        }

        if (uriIdCard == null || uriFace == null) {
            Toast.makeText(this, "Vui lòng chọn đủ 2 ảnh eKYC", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);

        // Bắt đầu quy trình tạo Auth -> Upload -> Firestore
        createAuthUser(email, pass, name, rawPhone, gender, dob, identityNum, permAddress, currAddress, job, incomeStr);
    }

    private void createAuthUser(String email, String password, String name, String rawPhone,
                                String gender, String dob, String idNum, String permAddr, String currAddr, String job, String incomeStr) {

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
                    String newUid = authResult.getUser().getUid();
                    secondaryAuth.signOut();

                    // Chuyển tiếp toàn bộ dữ liệu sang hàm upload
                    uploadImages(newUid, email, name, rawPhone, gender, dob, idNum, permAddr, currAddr, job, incomeStr);
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, "Lỗi tạo Auth: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void uploadImages(String uid, String email, String name, String rawPhone,
                              String gender, String dob, String idNum, String permAddr, String currAddr, String job, String incomeStr) {
        String pathId = "kyc/" + uid + "/id_card.jpg";
        String pathFace = "kyc/" + uid + "/face.jpg";

        uploadSingleImage(uriIdCard, pathId, urlId -> {
            uploadSingleImage(uriFace, pathFace, urlFace -> {
                saveToFirestore(uid, email, name, rawPhone, urlId, urlFace, gender, dob, idNum, permAddr, currAddr, job, incomeStr);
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

    private void saveToFirestore(String uid, String email, String name, String rawPhone, String urlId, String urlFace,
                                 String gender, String dob, String idNum, String permAddr, String currAddr, String job, String incomeStr) {

        String dbPhone = PhoneUtils.formatToDatabase(rawPhone);

        String balanceStr = etInitialBalance.getText().toString();
        double balance = balanceStr.isEmpty() ? 0 : Double.parseDouble(balanceStr);

        double income = incomeStr.isEmpty() ? 0 : Double.parseDouble(incomeStr);

        // 1. Tạo User Object và Set đầy đủ thông tin mới
        User newUser = new User(uid, name, email, dbPhone, "customer", new Timestamp(new Date()));
        newUser.setKycStatus("verified");
        newUser.setIdCardUrl(urlId);
        newUser.setFaceUrl(urlFace);
        newUser.setPin(null);

        // [MỚI] Set thông tin chi tiết
        newUser.setGender(gender);
        newUser.setDateOfBirth(dob);
        newUser.setIdentityNumber(idNum);
        newUser.setPermanentAddress(permAddr);
        newUser.setCurrentAddress(currAddr);
        newUser.setJobTitle(job);
        newUser.setMonthlyIncome(income);

        // 2. Tạo Tài khoản ngân hàng
        String accountNumber = "10" + (10000000 + new Random().nextInt(90000000));
        Account newAccount = new Account(accountNumber, uid, "checking", balance);

        // 3. Lưu Batch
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