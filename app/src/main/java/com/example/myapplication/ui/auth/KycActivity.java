package com.example.myapplication.ui.auth;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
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
import com.example.myapplication.ui.customer.CustomerMainActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import android.graphics.ImageDecoder;
import android.net.Uri;

import java.io.IOException;
import java.io.ByteArrayOutputStream;

public class KycActivity extends AppCompatActivity {

    private ImageView imgIdCard, imgFace;
    private Button btnPickId, btnPickFace;
    private Button btnCaptureId, btnCaptureFace, btnSubmitKyc;

    // Biến lưu ảnh tạm thời
    private Bitmap bitmapIdCard, bitmapFace;
    private boolean hasIdCard = false, hasFace = false;

    // Firebase
    private FirebaseStorage storage;
    private FirebaseFirestore db;
    private String uid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_kyc);

        // 1. Khởi tạo Firebase
        storage = FirebaseStorage.getInstance();
        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }

        // 2. Ánh xạ View
        imgIdCard = findViewById(R.id.imgIdCard);
        imgFace = findViewById(R.id.imgFace);
        btnCaptureId = findViewById(R.id.btnCaptureId);
        btnCaptureFace = findViewById(R.id.btnCaptureFace);
        btnSubmitKyc = findViewById(R.id.btnSubmitKyc);
        btnPickId = findViewById(R.id.btnPickId);
        btnPickFace = findViewById(R.id.btnPickFace);

        // Đảm bảo ban đầu nút gửi bị disable (phòng trường hợp layout chưa set)
        btnSubmitKyc.setEnabled(false);

        // 3. Xin quyền Camera (Runtime Permission)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.CAMERA},
                    100
            );
        }

        // 3b. Xin quyền đọc ảnh (gallery)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.READ_MEDIA_IMAGES},
                        101
                );
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},
                        102
                );
            }
        }

        // 4. Sự kiện chụp ảnh
        btnCaptureId.setOnClickListener(v -> {
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            launcherIdCard.launch(intent);
        });

        btnCaptureFace.setOnClickListener(v -> {
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            launcherFace.launch(intent);
        });

        // 4b. Sự kiện chọn ảnh từ gallery
        btnPickId.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            intent.setType("image/*");
            pickIdLauncher.launch(intent);
        });

        btnPickFace.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            intent.setType("image/*");
            pickFaceLauncher.launch(intent);
        });

        // 5. Sự kiện Gửi hồ sơ
        btnSubmitKyc.setOnClickListener(v -> startUploadProcess());
    }

    // --- XỬ LÝ KẾT QUẢ CAMERA ---

    // Kết quả chụp CCCD
    ActivityResultLauncher<Intent> launcherIdCard = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    bitmapIdCard = (Bitmap) result.getData().getExtras().get("data");
                    imgIdCard.setImageBitmap(bitmapIdCard);
                    imgIdCard.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    hasIdCard = true;
                    checkEnableButton();
                }
            });

    // Kết quả chụp Mặt
    ActivityResultLauncher<Intent> launcherFace = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    bitmapFace = (Bitmap) result.getData().getExtras().get("data");
                    imgFace.setImageBitmap(bitmapFace);
                    imgFace.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    hasFace = true;
                    checkEnableButton();
                }
            });

    // Chọn ảnh CCCD từ gallery
    private final ActivityResultLauncher<Intent> pickIdLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        try {
                            Bitmap bmp;
                            if (android.os.Build.VERSION.SDK_INT >= 28) {
                                ImageDecoder.Source source =
                                        ImageDecoder.createSource(getContentResolver(), uri);
                                bmp = ImageDecoder.decodeBitmap(source);
                            } else {
                                bmp = MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
                            }
                            bitmapIdCard = bmp;
                            imgIdCard.setImageBitmap(bitmapIdCard);
                            imgIdCard.setScaleType(ImageView.ScaleType.CENTER_CROP);
                            hasIdCard = true;
                            checkEnableButton();
                        } catch (IOException e) {
                            Toast.makeText(this, "Không đọc được ảnh CCCD", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            });

    // Chọn ảnh khuôn mặt từ gallery
    private final ActivityResultLauncher<Intent> pickFaceLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        try {
                            Bitmap bmp;
                            if (android.os.Build.VERSION.SDK_INT >= 28) {
                                ImageDecoder.Source source =
                                        ImageDecoder.createSource(getContentResolver(), uri);
                                bmp = ImageDecoder.decodeBitmap(source);
                            } else {
                                bmp = MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
                            }
                            bitmapFace = bmp;
                            imgFace.setImageBitmap(bitmapFace);
                            imgFace.setScaleType(ImageView.ScaleType.CENTER_CROP);
                            hasFace = true;
                            checkEnableButton();
                        } catch (IOException e) {
                            Toast.makeText(this, "Không đọc được ảnh khuôn mặt", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            });

    private void checkEnableButton() {
        // Chỉ hiện nút Gửi khi đã có đủ 2 ảnh
        if (hasIdCard && hasFace) {
            btnSubmitKyc.setEnabled(true);
        }
    }

    // --- LOGIC UPLOAD LÊN FIREBASE STORAGE ---

    private void startUploadProcess() {
        Toast.makeText(this, "Đang tải ảnh lên hệ thống...", Toast.LENGTH_SHORT).show();
        btnSubmitKyc.setEnabled(false); // Chặn bấm liên tục

        // Quy trình: Upload Ảnh 1 -> Lấy Link -> Upload Ảnh 2 -> Lấy Link -> Lưu DB

        // 1. Upload CCCD
        String pathId = "kyc/" + uid + "/id_card.jpg";
        uploadImageToStorage(bitmapIdCard, pathId, urlIdCard -> {

            // 2. Upload Face (Sau khi ảnh 1 xong)
            String pathFace = "kyc/" + uid + "/face.jpg";
            uploadImageToStorage(bitmapFace, pathFace, urlFace -> {

                // 3. Cập nhật vào Firestore
                updateUserProfile(urlIdCard, urlFace);
            });
        });
    }

    // Hàm upload chung
    private void uploadImageToStorage(Bitmap bitmap, String path, OnUploadCallback callback) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos); // Nén ảnh JPEG chất lượng 100
        byte[] data = baos.toByteArray();

        StorageReference ref = storage.getReference().child(path);

        ref.putBytes(data)
                .addOnSuccessListener(taskSnapshot -> {
                    // Upload xong, lấy đường dẫn tải về (Download URL)
                    ref.getDownloadUrl().addOnSuccessListener(uri -> {
                        callback.onSuccess(uri.toString());
                    });
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi upload: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    btnSubmitKyc.setEnabled(true);
                });
    }

    // Cập nhật thông tin User trong Firestore
    private void updateUserProfile(String urlIdCard, String urlFace) {
        db.collection("users").document(uid)
                .update(
                        "idCardUrl", urlIdCard,
                        "faceUrl", urlFace,
                        "kycStatus", "verified" // Đánh dấu đã xác minh
                )
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Xác minh danh tính thành công!", Toast.LENGTH_SHORT).show();
                    // Chuyển vào màn hình chính
                    Intent intent = new Intent(this, CustomerMainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi cập nhật hồ sơ: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    // Interface callback để xử lý bất đồng bộ
    interface OnUploadCallback {
        void onSuccess(String url);
    }
}
