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
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
// Import Model Request để tạo yêu cầu đồng bộ
import com.example.myapplication.model.Request;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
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
    private Button btnPickId, btnPickFace, btnCaptureFace, btnSubmitKyc;

    private Bitmap bitmapIdCard, bitmapFace;
    private boolean hasIdCard = false, hasFace = false;

    private FirebaseStorage storage;
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private String uid;
    private String userName = "Khách hàng mới"; // Để lưu tên người gửi

    // --- CÁC LAUNCHER CHỤP ẢNH/CHỌN ẢNH (GIỮ NGUYÊN 100% CỦA BẠN) ---
    private final ActivityResultLauncher<Intent> pickIdLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    try {
                        bitmapIdCard = loadBitmapFromUri(uri);
                        imgIdCard.setImageBitmap(bitmapIdCard);
                        hasIdCard = true;
                        checkEnableButton();
                    } catch (IOException e) {
                        Toast.makeText(this, "Lỗi đọc ảnh", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    private final ActivityResultLauncher<Intent> pickFaceLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    try {
                        bitmapFace = loadBitmapFromUri(uri);
                        imgFace.setImageBitmap(bitmapFace);
                        hasFace = true;
                        checkEnableButton();
                    } catch (IOException e) {
                        Toast.makeText(this, "Lỗi đọc ảnh", Toast.LENGTH_SHORT).show();
                    }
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
                            hasFace = true;
                            checkEnableButton();
                        } catch (IOException e) {
                            Toast.makeText(this, "Lỗi xử lý ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        }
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

        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            uid = currentUser.getUid();
            // Lấy tên để hiển thị trong Request (nếu có thể load từ db thì tốt hơn, nhưng tạm thời lấy từ auth hoặc mặc định)
            if (currentUser.getDisplayName() != null && !currentUser.getDisplayName().isEmpty()) {
                userName = currentUser.getDisplayName();
            } else {
                // Thử load tên từ Firestore nếu cần thiết, nhưng ở đây ta dùng tạm logic đơn giản
                // để tránh callback hell. User mới đăng ký nên tên chưa chắc đã cache kịp.
            }
        }

        imgIdCard = findViewById(R.id.imgIdCard);
        imgFace = findViewById(R.id.imgFace);

        btnPickId = findViewById(R.id.btnPickId);
        btnPickFace = findViewById(R.id.btnPickFace);
        btnCaptureFace = findViewById(R.id.btnCaptureFace);
        btnSubmitKyc = findViewById(R.id.btnSubmitKyc);

        btnSubmitKyc.setEnabled(false);

        btnPickId.setOnClickListener(v -> {
            if (checkStoragePermission()) openGallery(pickIdLauncher);
        });

        btnPickFace.setOnClickListener(v -> {
            if (checkStoragePermission()) openGallery(pickFaceLauncher);
        });

        btnCaptureFace.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                Intent intent = new Intent(this, ImageCaptureActivity.class);
                intent.putExtra("USE_FRONT_CAMERA", true);
                captureFaceLauncher.launch(intent);
            } else {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, 100);
            }
        });

        btnSubmitKyc.setOnClickListener(v -> startUploadProcess());
    }

    // --- CÁC HÀM HỖ TRỢ XỬ LÝ ẢNH (GIỮ NGUYÊN) ---
    private void openGallery(ActivityResultLauncher<Intent> launcher) {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        launcher.launch(intent);
    }

    private Bitmap loadBitmapFromUri(Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.Source source = ImageDecoder.createSource(getContentResolver(), uri);
            return ImageDecoder.decodeBitmap(source);
        } else {
            return MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
        }
    }

    private Bitmap rotateImageIfRequired(String imagePath) throws IOException {
        Bitmap bitmap = BitmapFactory.decodeFile(imagePath);
        ExifInterface exif = new ExifInterface(imagePath);
        int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);

        int rotationInDegrees = 0;
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90: rotationInDegrees = 90; break;
            case ExifInterface.ORIENTATION_ROTATE_180: rotationInDegrees = 180; break;
            case ExifInterface.ORIENTATION_ROTATE_270: rotationInDegrees = 270; break;
        }

        if (rotationInDegrees == 0 && bitmap.getWidth() > bitmap.getHeight()) {
            rotationInDegrees = 90;
        }

        if (rotationInDegrees != 0) {
            Matrix matrix = new Matrix();
            matrix.postRotate(rotationInDegrees);
            Bitmap rotatedBitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            bitmap.recycle();
            return rotatedBitmap;
        }
        return bitmap;
    }

    private boolean checkStoragePermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.READ_MEDIA_IMAGES}, 200);
                return false;
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 200);
                return false;
            }
        }
        return true;
    }

    private void checkEnableButton() {
        if (hasIdCard && hasFace) btnSubmitKyc.setEnabled(true);
    }

    // --- UPLOAD FIREBASE & TẠO REQUEST ---

    private void startUploadProcess() {
        Toast.makeText(this, "Đang tải hồ sơ...", Toast.LENGTH_SHORT).show();
        btnSubmitKyc.setEnabled(false);

        String pathId = "kyc/" + uid + "/id_card.jpg";
        uploadImageToStorage(bitmapIdCard, pathId, urlIdCard -> {

            String pathFace = "kyc/" + uid + "/face.jpg";
            uploadImageToStorage(bitmapFace, pathFace, urlFace -> {
                // Khi đã có 2 URL ảnh -> Gọi hàm tạo Request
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
                .addOnSuccessListener(taskSnapshot -> ref.getDownloadUrl().addOnSuccessListener(uri -> callback.onSuccess(uri.toString())))
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi upload ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    btnSubmitKyc.setEnabled(true);
                });
    }

    // --- [LOGIC MỚI] TẠO REQUEST KYC VÀO COLLECTION 'REQUESTS' ---
    private void submitKycRequest(String urlIdCard, String urlFace) {
        // 1. Vẫn update vào User Profile để lưu trữ ảnh lâu dài
        Map<String, Object> userUpdate = new HashMap<>();
        userUpdate.put("idCardUrl", urlIdCard);
        userUpdate.put("faceUrl", urlFace);
        userUpdate.put("kycStatus", "submitted_for_review");

        db.collection("users").document(uid).update(userUpdate);

        // 2. Tạo Request gửi cho Officer
        String requestId = UUID.randomUUID().toString();

        // Data của Request này chứa 2 cái link ảnh
        Map<String, Object> kycData = new HashMap<>();
        kycData.put("idCardUrl", urlIdCard);
        kycData.put("faceUrl", urlFace);

        // Nếu chưa có tên thì lấy tạm email hoặc ID
        String displayRequesterName = (mAuth.getCurrentUser().getEmail() != null)
                ? mAuth.getCurrentUser().getEmail()
                : "User " + uid.substring(0,5);

        Request request = new Request(
                requestId,
                uid,
                displayRequesterName,
                "KYC_REQUEST", // Loại yêu cầu là KYC
                kycData
        );

        // Lưu vào bảng requests
        db.collection("requests").document(requestId).set(request)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Hồ sơ đã gửi! Vui lòng chờ duyệt.", Toast.LENGTH_LONG).show();

                    // Đăng xuất và về màn hình đăng nhập
                    FirebaseAuth.getInstance().signOut();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi tạo yêu cầu: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    btnSubmitKyc.setEnabled(true);
                });
    }

    interface OnUploadCallback {
        void onSuccess(String url);
    }
}