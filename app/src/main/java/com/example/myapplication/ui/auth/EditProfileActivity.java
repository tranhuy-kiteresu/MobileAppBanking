package com.example.myapplication.ui.auth;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.PhoneUtils;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class EditProfileActivity extends AppCompatActivity {

    private EditText etName, etPhone;
    private ImageView imgIdCard, imgFace;
    private TextView tvReason;
    private Button btnResubmit;

    private FirebaseFirestore db;
    private FirebaseStorage storage;
    private String uid;

    // Biến lưu Uri ảnh mới (nếu người dùng chọn lại)
    private Uri newUriIdCard, newUriFace;
    // Biến lưu Url ảnh cũ (lấy từ Firestore)
    private String oldUrlIdCard, oldUrlFace;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        db = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();
        uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        initViews();
        loadCurrentInfo();

        // 1. Sự kiện ảnh CCCD: CHỈ CHO CHỌN TỪ THƯ VIỆN
        imgIdCard.setOnClickListener(v -> pickGalleryLauncher.launch("image/*"));

        // 2. Sự kiện ảnh Chân dung: CHO CHỌN HOẶC CHỤP
        imgFace.setOnClickListener(v -> showFaceImageOptions());

        // 3. Nút Gửi lại
        btnResubmit.setOnClickListener(v -> handleResubmit());
    }

    private void initViews() {
        etName = findViewById(R.id.etFullName);
        etPhone = findViewById(R.id.etPhone);
        imgIdCard = findViewById(R.id.imgIdCard);
        imgFace = findViewById(R.id.imgFace);
        tvReason = findViewById(R.id.tvReason);
        btnResubmit = findViewById(R.id.btnResubmit);
    }

    private void showFaceImageOptions() {
        String[] options = {"Chụp ảnh mới", "Chọn từ thư viện"};
        new AlertDialog.Builder(this)
                .setTitle("Cập nhật ảnh chân dung")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        // Chọn chụp ảnh -> Kiểm tra quyền Camera
                        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            Intent intent = new Intent(this, ImageCaptureActivity.class);
                            intent.putExtra("USE_FRONT_CAMERA", true);
                            captureCameraLauncher.launch(intent);
                        } else {
                            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, 100);
                        }
                    } else {
                        // Chọn thư viện -> Dùng Launcher thư viện riêng cho Face
                        pickFaceGalleryLauncher.launch("image/*");
                    }
                })
                .show();
    }

    // --- CÁC LAUNCHER ---

    // A. Launcher Thư viện cho CCCD
    private final ActivityResultLauncher<String> pickGalleryLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    newUriIdCard = uri;
                    imgIdCard.setImageURI(uri);
                }
            });

    // B. Launcher Thư viện cho Face
    private final ActivityResultLauncher<String> pickFaceGalleryLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    newUriFace = uri;
                    imgFace.setImageURI(uri);
                }
            });

    // C. Launcher Camera cho Face (Dùng ImageCaptureActivity của bạn)
    private final ActivityResultLauncher<Intent> captureCameraLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String path = result.getData().getStringExtra("IMAGE_PATH");
                    if (path != null) {
                        newUriFace = Uri.fromFile(new File(path));
                        imgFace.setImageURI(newUriFace);
                    }
                }
            });

    // --- LOGIC LOAD & UPLOAD ---

    private void loadCurrentInfo() {
        db.collection("users").document(uid).get().addOnSuccessListener(snapshot -> {
            User user = snapshot.toObject(User.class);
            if (user != null) {
                etName.setText(user.getFullName());
                etPhone.setText(PhoneUtils.formatToDisplay(user.getPhoneNumber()));
                tvReason.setText("Lý do từ chối: " + user.getRejectionReason());

                oldUrlIdCard = user.getIdCardUrl();
                oldUrlFace = user.getFaceUrl();

                if (oldUrlIdCard != null) Glide.with(this).load(oldUrlIdCard).into(imgIdCard);
                if (oldUrlFace != null) Glide.with(this).load(oldUrlFace).into(imgFace);
            }
        });
    }

    private void handleResubmit() {
        btnResubmit.setEnabled(false);
        Toast.makeText(this, "Đang xử lý...", Toast.LENGTH_SHORT).show();

        // Upload CCCD (Nếu có ảnh mới) -> Upload Face (Nếu có ảnh mới) -> Update DB
        uploadIdCard();
    }

    private void uploadIdCard() {
        if (newUriIdCard != null) {
            uploadImage(newUriIdCard, "kyc/" + uid + "/id_card.jpg", url -> uploadFace(url));
        } else {
            uploadFace(oldUrlIdCard); // Dùng lại ảnh cũ
        }
    }

    private void uploadFace(String finalUrlIdCard) {
        if (newUriFace != null) {
            uploadImage(newUriFace, "kyc/" + uid + "/face.jpg", url -> updateFirestore(finalUrlIdCard, url));
        } else {
            updateFirestore(finalUrlIdCard, oldUrlFace); // Dùng lại ảnh cũ
        }
    }

    private void uploadImage(Uri uri, String path, OnUploadListener listener) {
        StorageReference ref = storage.getReference().child(path);
        ref.putFile(uri).addOnSuccessListener(t ->
                ref.getDownloadUrl().addOnSuccessListener(u -> listener.onSuccess(u.toString()))
        ).addOnFailureListener(e -> {
            Toast.makeText(this, "Lỗi upload: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            btnResubmit.setEnabled(true);
        });
    }

    private void updateFirestore(String urlId, String urlFace) {
        String name = etName.getText().toString().trim();
        String phone = PhoneUtils.formatToDatabase(etPhone.getText().toString().trim());

        Map<String, Object> updates = new HashMap<>();
        updates.put("fullName", name);
        updates.put("phoneNumber", phone);
        updates.put("idCardUrl", urlId);
        updates.put("faceUrl", urlFace);
        updates.put("kycStatus", "submitted_for_review");
        updates.put("rejectionReason", null); // Xóa lý do từ chối

        db.collection("users").document(uid).update(updates)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Đã cập nhật hồ sơ! Vui lòng chờ duyệt.", Toast.LENGTH_LONG).show();

                    // Đăng xuất và về màn hình Login
                    FirebaseAuth.getInstance().signOut();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                });
    }

    interface OnUploadListener { void onSuccess(String url); }
}