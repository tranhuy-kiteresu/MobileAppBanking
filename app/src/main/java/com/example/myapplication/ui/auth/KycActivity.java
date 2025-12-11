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
// import com.example.myapplication.ui.customer.CustomerMainActivity; // <-- BỎ: Không vào màn hình chính nữa
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

public class KycActivity extends AppCompatActivity {

    private ImageView imgIdCard, imgFace;
    private Button btnPickId, btnPickFace, btnCaptureFace, btnSubmitKyc;

    private Bitmap bitmapIdCard, bitmapFace;
    private boolean hasIdCard = false, hasFace = false;

    private FirebaseStorage storage;
    private FirebaseFirestore db;
    private String uid;

    // --- GIỮ NGUYÊN CÁC LAUNCHER CỦA BẠN VÀ ĐỒNG ĐỘI ---

    // 1. LAUNCHER CHỌN ẢNH TỪ GALLERY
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

    // 2. LAUNCHER CHỤP ẢNH (CAMERA X - Của bạn bạn viết)
    private final ActivityResultLauncher<Intent> captureFaceLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String path = result.getData().getStringExtra("IMAGE_PATH");
                    if (path != null) {
                        try {
                            // Gọi hàm xoay ảnh thông minh (Logic của bạn)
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

        storage = FirebaseStorage.getInstance();
        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }

        // Ánh xạ View
        imgIdCard = findViewById(R.id.imgIdCard);
        imgFace = findViewById(R.id.imgFace);

        btnPickId = findViewById(R.id.btnPickId);
        btnPickFace = findViewById(R.id.btnPickFace);
        btnCaptureFace = findViewById(R.id.btnCaptureFace);
        btnSubmitKyc = findViewById(R.id.btnSubmitKyc);

        btnSubmitKyc.setEnabled(false);

        // Sự kiện Click (Giữ nguyên logic permission)
        btnPickId.setOnClickListener(v -> {
            if (checkStoragePermission()) openGallery(pickIdLauncher);
        });

        btnPickFace.setOnClickListener(v -> {
            if (checkStoragePermission()) openGallery(pickFaceLauncher);
        });

        btnCaptureFace.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                // Gọi Activity chụp ảnh của bạn bạn viết
                Intent intent = new Intent(this, ImageCaptureActivity.class);
                intent.putExtra("USE_FRONT_CAMERA", true);
                captureFaceLauncher.launch(intent);
            } else {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, 100);
            }
        });

        btnSubmitKyc.setOnClickListener(v -> startUploadProcess());
    }

    // --- CÁC HÀM HỖ TRỢ (GIỮ NGUYÊN) ---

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

    // --- HÀM FIX LỖI XOAY ẢNH (GIỮ NGUYÊN) ---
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
        if (hasIdCard && hasFace) {
            btnSubmitKyc.setEnabled(true);
        }
    }

    // --- UPLOAD FIREBASE ---

    private void startUploadProcess() {
        Toast.makeText(this, "Đang tải hồ sơ...", Toast.LENGTH_SHORT).show();
        btnSubmitKyc.setEnabled(false);

        String pathId = "kyc/" + uid + "/id_card.jpg";
        uploadImageToStorage(bitmapIdCard, pathId, urlIdCard -> {

            String pathFace = "kyc/" + uid + "/face.jpg";
            uploadImageToStorage(bitmapFace, pathFace, urlFace -> {
                // Có đủ 2 ảnh rồi -> Gọi hàm cập nhật
                updateUserProfile(urlIdCard, urlFace);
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
                    Toast.makeText(this, "Lỗi upload: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    btnSubmitKyc.setEnabled(true);
                });
    }

    // --- THAY ĐỔI DUY NHẤT Ở ĐÂY: LOGIC SAU KHI UPLOAD XONG ---
    private void updateUserProfile(String urlIdCard, String urlFace) {
        db.collection("users").document(uid)
                .update(
                        "idCardUrl", urlIdCard,
                        "faceUrl", urlFace,

                        // 1. Đổi trạng thái thành: CHỜ DUYỆT (Thay vì "verified")
                        "kycStatus", "submitted_for_review"
                )
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Hồ sơ đã gửi! Vui lòng chờ duyệt.", Toast.LENGTH_LONG).show();

                    // 2. Đăng xuất ngay lập tức
                    FirebaseAuth.getInstance().signOut();

                    // 3. Đuổi về màn hình Login
                    Intent intent = new Intent(this, LoginActivity.class);
                    // Xóa back stack để không quay lại được
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi cập nhật: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    btnSubmitKyc.setEnabled(true);
                });
    }

    interface OnUploadCallback {
        void onSuccess(String url);
    }
}