package com.example.myapplication.ui.auth; // Hoặc ui.customer tùy bạn

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.example.myapplication.R;
import com.example.myapplication.utils.FaceRecognitionHelper;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FaceAuthActivity extends AppCompatActivity {

    private PreviewView previewView;
    private Button btnCapture;
    private ProgressBar progressBar;

    private ImageCapture imageCapture;
    private ExecutorService cameraExecutor;
    private FaceRecognitionHelper faceHelper;
    private String registeredFaceUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_face_auth);

        // 1. Nhận URL ảnh gốc từ TransferActivity
        registeredFaceUrl = getIntent().getStringExtra("FACE_URL");
        if (registeredFaceUrl == null) {
            Toast.makeText(this, "Lỗi: Không tìm thấy dữ liệu khuôn mặt gốc", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // 2. Khởi tạo AI Helper
        try {
            faceHelper = new FaceRecognitionHelper(this);
        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "Lỗi khởi tạo AI", Toast.LENGTH_SHORT).show();
        }

        previewView = findViewById(R.id.previewView);
        btnCapture = findViewById(R.id.btnCapture);
        progressBar = findViewById(R.id.progressBar);

        // 3. Xin quyền Camera
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, 100);
        }

        cameraExecutor = Executors.newSingleThreadExecutor();

        btnCapture.setOnClickListener(v -> takePhotoAndCompare());
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                imageCapture = new ImageCapture.Builder().build();

                // Dùng camera trước để Selfie
                CameraSelector cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA;

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture);

            } catch (ExecutionException | InterruptedException e) {
                Toast.makeText(this, "Không mở được camera", Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void takePhotoAndCompare() {
        if (imageCapture == null) return;

        // Hiệu ứng Loading
        progressBar.setVisibility(View.VISIBLE);
        btnCapture.setEnabled(false);
        btnCapture.setText("Đang xử lý...");

        // Tạo file tạm
        File photoFile = new File(getExternalCacheDir(), "face_auth_temp.jpg");
        ImageCapture.OutputFileOptions outputOptions = new ImageCapture.OutputFileOptions.Builder(photoFile).build();

        imageCapture.takePicture(outputOptions, ContextCompat.getMainExecutor(this), new ImageCapture.OnImageSavedCallback() {
            @Override
            public void onImageSaved(@NonNull ImageCapture.OutputFileResults outputFileResults) {
                // Ảnh đã lưu -> Chuyển thành Bitmap
                Bitmap capturedBitmap = BitmapFactory.decodeFile(photoFile.getAbsolutePath());

                // Xoay ảnh nếu cần (thường Camera trước hay bị xoay/lật)
                // Ở đây mình làm đơn giản, nếu bị ngược bạn cần Matrix rotate

                // Tải ảnh gốc và so sánh
                downloadAndCompare(capturedBitmap);
            }

            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                progressBar.setVisibility(View.GONE);
                btnCapture.setEnabled(true);
                Toast.makeText(FaceAuthActivity.this, "Lỗi chụp ảnh: " + exception.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void downloadAndCompare(Bitmap capturedBitmap) {
        Glide.with(this)
                .asBitmap()
                .load(registeredFaceUrl)
                .into(new CustomTarget<Bitmap>() {
                    @Override
                    public void onResourceReady(@NonNull Bitmap originalBitmap, @Nullable Transition<? super Bitmap> transition) {

                        // SO SÁNH (Chạy trên background thread để ko đơ UI)
                        cameraExecutor.execute(() -> {
                            float distance = faceHelper.compareFaces(capturedBitmap, originalBitmap);

                            // Quay lại Main Thread để cập nhật UI
                            runOnUiThread(() -> {
                                progressBar.setVisibility(View.GONE);
                                if (distance < 0.7f) { // Ngưỡng chấp nhận
                                    Toast.makeText(FaceAuthActivity.this, "Xác thực thành công!", Toast.LENGTH_SHORT).show();
                                    setResult(RESULT_OK);
                                    finish();
                                } else {
                                    btnCapture.setEnabled(true);
                                    btnCapture.setText("THỬ LẠI");
                                    Toast.makeText(FaceAuthActivity.this, "Khuôn mặt không khớp (" + String.format("%.2f", distance) + ")", Toast.LENGTH_LONG).show();
                                }
                            });
                        });
                    }

                    @Override
                    public void onLoadCleared(@Nullable Drawable placeholder) {}

                    @Override
                    public void onLoadFailed(@Nullable Drawable errorDrawable) {
                        progressBar.setVisibility(View.GONE);
                        btnCapture.setEnabled(true);
                        Toast.makeText(FaceAuthActivity.this, "Lỗi tải ảnh gốc", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cameraExecutor.shutdown();
    }
}