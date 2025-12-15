package com.example.myapplication.ui.auth;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
import com.example.myapplication.model.Request;
import com.example.myapplication.ui.auth.LoginActivity;
import com.example.myapplication.ui.auth.ImageCaptureActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class KycActivity extends AppCompatActivity {

    private ImageView imgIdCard, imgFace;
    private Button btnPickId, btnCaptureId, btnPickFace, btnCaptureFace, btnSubmitKyc;

    private EditText etIdNumber, etDob;
    private RadioGroup rgGender;
    private RadioButton rbMale, rbFemale;

    private Bitmap bitmapIdCard, bitmapFace;
    private boolean hasIdCard = false, hasFace = false;

    private FirebaseStorage storage;
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private String uid;

    // [MỚI] Biến lưu thông tin định danh để gửi kèm Request
    private String currentUserName = "User";
    private String currentUserPhone = "";

    // --- LAUNCHERS (GIỮ NGUYÊN) ---
    private final ActivityResultLauncher<Intent> pickIdLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    try {
                        bitmapIdCard = loadBitmapFromUri(result.getData().getData());
                        imgIdCard.setImageBitmap(bitmapIdCard);
                        hasIdCard = true; checkEnableButton();
                    } catch (IOException e) { e.printStackTrace(); }
                }
            });

    private final ActivityResultLauncher<Intent> captureIdLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String path = result.getData().getStringExtra("IMAGE_PATH");
                    if (path != null) {
                        try {
                            bitmapIdCard = rotateImageIfRequired(path);
                            imgIdCard.setImageBitmap(bitmapIdCard);
                            hasIdCard = true; checkEnableButton();
                        } catch (IOException e) { e.printStackTrace(); }
                    }
                }
            });

    private final ActivityResultLauncher<Intent> pickFaceLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    try {
                        bitmapFace = loadBitmapFromUri(result.getData().getData());
                        imgFace.setImageBitmap(bitmapFace);
                        hasFace = true; checkEnableButton();
                    } catch (IOException e) { e.printStackTrace(); }
                }
            });

    private final ActivityResultLauncher<Intent> captureFaceLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String path = result.getData().getStringExtra("IMAGE_PATH");
                    if (path != null) {
                        try {
                            bitmapFace = rotateImageIfRequired(path);
                            imgFace.setImageBitmap(bitmapFace);
                            hasFace = true; checkEnableButton();
                        } catch (IOException e) { e.printStackTrace(); }
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_kyc);

        mAuth = FirebaseAuth.getInstance();
        storage = FirebaseStorage.getInstance();
        db = FirebaseFirestore.getInstance();

        if (mAuth.getCurrentUser() != null) {
            uid = mAuth.getCurrentUser().getUid();
        }

        initViews();

        // [MỚI] Load thông tin User để lấy SĐT
        loadUserInfo();

        // Sự kiện các nút bấm (GIỮ NGUYÊN)
        btnPickId.setOnClickListener(v -> { if (checkStoragePermission()) openGallery(pickIdLauncher); });
        btnCaptureId.setOnClickListener(v -> {
            if (checkCameraPermission()) {
                Intent intent = new Intent(this, ImageCaptureActivity.class);
                intent.putExtra("USE_FRONT_CAMERA", false);
                captureIdLauncher.launch(intent);
            }
        });

        btnPickFace.setOnClickListener(v -> { if (checkStoragePermission()) openGallery(pickFaceLauncher); });
        btnCaptureFace.setOnClickListener(v -> {
            if (checkCameraPermission()) {
                Intent intent = new Intent(this, ImageCaptureActivity.class);
                intent.putExtra("USE_FRONT_CAMERA", true);
                captureFaceLauncher.launch(intent);
            }
        });

        btnSubmitKyc.setOnClickListener(v -> {
            if (validateInputs()) startUploadProcess();
        });
    }

    private void initViews() {
        imgIdCard = findViewById(R.id.imgIdCard);
        imgFace = findViewById(R.id.imgFace);
        btnPickId = findViewById(R.id.btnPickId);
        btnCaptureId = findViewById(R.id.btnCaptureId);
        btnPickFace = findViewById(R.id.btnPickFace);
        btnCaptureFace = findViewById(R.id.btnCaptureFace);
        btnSubmitKyc = findViewById(R.id.btnSubmitKyc);
        etIdNumber = findViewById(R.id.etKycIdNumber);
        etDob = findViewById(R.id.etKycDob);
        rgGender = findViewById(R.id.rgKycGender);
        rbMale = findViewById(R.id.rbMale);
        rbFemale = findViewById(R.id.rbFemale);
        btnSubmitKyc.setEnabled(false);
    }

    // [HÀM MỚI] Lấy thông tin user (Tên + SĐT)
    private void loadUserInfo() {
        if (uid == null) return;
        db.collection("users").document(uid).get().addOnSuccessListener(doc -> {
            if (doc.exists()) {
                String name = doc.getString("fullName");
                String phone = doc.getString("phoneNumber");

                if (name != null) currentUserName = name;
                if (phone != null) currentUserPhone = phone;
            }
        });
    }

    private boolean validateInputs() {
        if (etIdNumber.getText().toString().trim().isEmpty()) { etIdNumber.setError("Vui lòng nhập số CCCD"); return false; }
        if (etDob.getText().toString().trim().isEmpty()) { etDob.setError("Vui lòng nhập ngày sinh"); return false; }
        if (rgGender.getCheckedRadioButtonId() == -1) { Toast.makeText(this, "Vui lòng chọn giới tính", Toast.LENGTH_SHORT).show(); return false; }
        return true;
    }

    // --- CÁC HÀM XỬ LÝ ẢNH & PERMISSION (GIỮ NGUYÊN) ---
    private void openGallery(ActivityResultLauncher<Intent> launcher) {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        launcher.launch(intent);
    }

    private Bitmap loadBitmapFromUri(Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.Source source = ImageDecoder.createSource(getContentResolver(), uri);
            return ImageDecoder.decodeBitmap(source);
        } else { return MediaStore.Images.Media.getBitmap(getContentResolver(), uri); }
    }

    private Bitmap rotateImageIfRequired(String imagePath) throws IOException {
        Bitmap bitmap = BitmapFactory.decodeFile(imagePath);
        ExifInterface exif = new ExifInterface(imagePath);
        int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        int rotation = 0;
        if (orientation == ExifInterface.ORIENTATION_ROTATE_90) rotation = 90;
        else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) rotation = 180;
        else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) rotation = 270;

        if (rotation == 0 && bitmap.getWidth() > bitmap.getHeight()) rotation = 90;

        if (rotation != 0) {
            Matrix matrix = new Matrix();
            matrix.postRotate(rotation);
            Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            bitmap.recycle();
            return rotated;
        }
        return bitmap;
    }

    private boolean checkStoragePermission() {
        String perm = (Build.VERSION.SDK_INT >= 33) ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{perm}, 200); return false;
        } return true;
    }

    private boolean checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, 100); return false;
        } return true;
    }

    private void checkEnableButton() { if (hasIdCard && hasFace) btnSubmitKyc.setEnabled(true); }

    // --- UPLOAD & SUBMIT (ĐÃ SỬA LỖI) ---
    private void startUploadProcess() {
        Toast.makeText(this, "Đang tải hồ sơ...", Toast.LENGTH_SHORT).show();
        btnSubmitKyc.setEnabled(false);

        String pathId = "kyc/" + uid + "/id_card.jpg";
        uploadImageToStorage(bitmapIdCard, pathId, urlIdCard -> {
            String pathFace = "kyc/" + uid + "/face.jpg";
            uploadImageToStorage(bitmapFace, pathFace, urlFace -> {
                submitKycRequest(urlIdCard, urlFace);
            });
        });
    }

    private void uploadImageToStorage(Bitmap bitmap, String path, OnUploadCallback callback) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
        byte[] data = baos.toByteArray();

        StorageReference ref = storage.getReference().child(path);
        ref.putBytes(data)
                .addOnSuccessListener(task -> ref.getDownloadUrl().addOnSuccessListener(uri -> callback.onSuccess(uri.toString())))
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi upload ảnh", Toast.LENGTH_SHORT).show();
                    btnSubmitKyc.setEnabled(true);
                });
    }

    private void submitKycRequest(String urlIdCard, String urlFace) {
        String idNumber = etIdNumber.getText().toString().trim();
        String dob = etDob.getText().toString().trim();
        String gender = rbMale.isChecked() ? "Nam" : "Nữ";

        // 1. Cập nhật User
        Map<String, Object> userUpdate = new HashMap<>();
        userUpdate.put("idCardUrl", urlIdCard);
        userUpdate.put("faceUrl", urlFace);
        userUpdate.put("kycStatus", "submitted_for_review");
        userUpdate.put("identityNumber", idNumber);
        userUpdate.put("dateOfBirth", dob);
        userUpdate.put("gender", gender);
        db.collection("users").document(uid).update(userUpdate);

        // 2. Tạo Request (Dữ liệu kèm theo)
        Map<String, Object> kycData = new HashMap<>();
        kycData.put("idCardUrl", urlIdCard);
        kycData.put("faceUrl", urlFace);
        kycData.put("identityNumber", idNumber);
        kycData.put("dateOfBirth", dob);
        kycData.put("gender", gender);

        String requestId = UUID.randomUUID().toString();

        // [SỬA LỖI] Tạo Request đúng chuẩn Model mới
        Request request = new Request(
                requestId,
                uid,
                currentUserName,  // Tên thật
                currentUserPhone, // SĐT thật (đã load ở onCreate)
                "KYC_REQUEST",
                kycData
        );

        db.collection("requests").document(requestId).set(request)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Hồ sơ đã gửi! Vui lòng chờ duyệt.", Toast.LENGTH_LONG).show();
                    FirebaseAuth.getInstance().signOut();
                    startActivity(new Intent(this, LoginActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi tạo yêu cầu: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    btnSubmitKyc.setEnabled(true);
                });
    }

    interface OnUploadCallback { void onSuccess(String url); }
}