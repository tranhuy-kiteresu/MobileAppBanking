package com.example.myapplication.ui.auth;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ImageCaptureActivity extends AppCompatActivity {

    private PreviewView viewFinder;
    private ImageView imgReview;
    private ImageButton btnCapture;
    private LinearLayout layoutConfirm;
    private Button btnRetake, btnConfirm;
    private ProgressBar progressBar;
    private TextView tvInstruction;

    private ImageCapture imageCapture;
    private ExecutorService cameraExecutor;
    private File photoFile;
    private boolean isFrontCamera = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_capture);

        isFrontCamera = getIntent().getBooleanExtra("USE_FRONT_CAMERA", false);

        viewFinder = findViewById(R.id.viewFinder);
        imgReview = findViewById(R.id.imgReview);
        btnCapture = findViewById(R.id.btnCapture);
        layoutConfirm = findViewById(R.id.layoutConfirm);
        btnRetake = findViewById(R.id.btnRetake);
        btnConfirm = findViewById(R.id.btnConfirm);
        progressBar = findViewById(R.id.progressBar);
        tvInstruction = findViewById(R.id.tvInstruction);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, 100);
        }

        cameraExecutor = Executors.newSingleThreadExecutor();

        btnCapture.setOnClickListener(v -> takePhoto());
        btnRetake.setOnClickListener(v -> resetUI());
        btnConfirm.setOnClickListener(v -> returnResult());
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(viewFinder.getSurfaceProvider());

                imageCapture = new ImageCapture.Builder().build();

                // --- [ĐOẠN NÀY LÀ LOGIC CŨ CỦA BẠN] ---
                CameraSelector cameraSelector = isFrontCamera ?
                        CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA;

                cameraProvider.unbindAll();

                // --- [CHỈ THÊM TRY-CATCH ĐỂ KHÔNG CRASH TRÊN MÁY ẢO] ---
                try {
                    // Cố gắng mở đúng camera yêu cầu (Logic gốc)
                    cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture);
                } catch (IllegalArgumentException e) {
                    // Nếu máy ảo lỗi không tìm thấy Cam Sau/Trước -> Mở đại camera nào cũng được (Webcam)
                    CameraSelector anyCamera = CameraSelector.DEFAULT_BACK_CAMERA;
                    // Thử lại lần nữa (thường máy ảo sẽ nhận cái này)
                    try {
                        // Nếu vẫn lỗi, dùng builder rỗng để lấy camera đầu tiên tìm thấy
                        anyCamera = new CameraSelector.Builder().build();
                        cameraProvider.bindToLifecycle(this, anyCamera, preview, imageCapture);
                    } catch (Exception ex) {
                        Toast.makeText(this, "Lỗi: Máy ảo không nhận Camera", Toast.LENGTH_SHORT).show();
                    }
                }
                // -------------------------------------------------------

            } catch (ExecutionException | InterruptedException e) {
                Toast.makeText(this, "Không mở được camera", Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void takePhoto() {
        if (imageCapture == null) return;

        // Code cũ: Lấy góc xoay (Có thêm try-catch nhỏ để an toàn)
        try {
            int rotation = getWindowManager().getDefaultDisplay().getRotation();
            imageCapture.setTargetRotation(rotation);
        } catch (Exception e) { }

        progressBar.setVisibility(View.VISIBLE);
        btnCapture.setEnabled(false);

        photoFile = new File(getExternalCacheDir(), "temp_capture_" + System.currentTimeMillis() + ".jpg");
        ImageCapture.OutputFileOptions outputOptions = new ImageCapture.OutputFileOptions.Builder(photoFile).build();

        imageCapture.takePicture(outputOptions, ContextCompat.getMainExecutor(this), new ImageCapture.OnImageSavedCallback() {
            @Override
            public void onImageSaved(@NonNull ImageCapture.OutputFileResults outputFileResults) {
                progressBar.setVisibility(View.GONE);
                showReviewUI();
            }

            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                progressBar.setVisibility(View.GONE);
                btnCapture.setEnabled(true);
                Toast.makeText(ImageCaptureActivity.this, "Lỗi: " + exception.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showReviewUI() {
        Bitmap bitmap = BitmapFactory.decodeFile(photoFile.getAbsolutePath());

        try {
            ExifInterface exif = new ExifInterface(photoFile.getAbsolutePath());
            int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED);

            int rotationInDegrees = 0;
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    rotationInDegrees = 90;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    rotationInDegrees = 180;
                    break;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    rotationInDegrees = 270;
                    break;
            }

            if (rotationInDegrees != 0) {
                Matrix matrix = new Matrix();
                matrix.postRotate(rotationInDegrees);
                bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            }

        } catch (IOException e) {
            e.printStackTrace();
        }

        imgReview.setImageBitmap(bitmap);
        imgReview.setVisibility(View.VISIBLE);
        viewFinder.setVisibility(View.GONE);

        btnCapture.setVisibility(View.GONE);
        tvInstruction.setVisibility(View.GONE);
        layoutConfirm.setVisibility(View.VISIBLE);
    }

    private void resetUI() {
        imgReview.setVisibility(View.GONE);
        viewFinder.setVisibility(View.VISIBLE);

        btnCapture.setVisibility(View.VISIBLE);
        btnCapture.setEnabled(true);
        tvInstruction.setVisibility(View.VISIBLE);
        layoutConfirm.setVisibility(View.GONE);

        if (photoFile != null && photoFile.exists()) photoFile.delete();
    }

    private void returnResult() {
        Intent resultIntent = new Intent();
        resultIntent.putExtra("IMAGE_PATH", photoFile.getAbsolutePath());
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
    }
}