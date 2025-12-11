package com.example.myapplication.ui.customer;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
import com.example.myapplication.utils.QRCodeScannerHelper;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.io.IOException;

public class ScanTransferActivity extends AppCompatActivity {

    private PreviewView previewView;
    private QRCodeScannerHelper qrScannerHelper;

    // Launcher xin quyền Camera
    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    startCamera();
                } else {
                    Toast.makeText(this, "Cần cấp quyền Camera để quét mã", Toast.LENGTH_SHORT).show();
                    finish(); // Không có quyền thì đóng luôn màn hình
                }
            });

    // Launcher chọn ảnh từ thư viện
    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    processImageFromGallery(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan_transfer);

        // 1. Ánh xạ View
        previewView = findViewById(R.id.scanPreviewView);
        Button btnPickGallery = findViewById(R.id.btnPickFromGallery);
        ImageButton btnClose = findViewById(R.id.btnCloseScanner);

        // 2. Cấu hình Camera Scanner (Live Scan)
        qrScannerHelper = new QRCodeScannerHelper(this, this, previewView, new QRCodeScannerHelper.QRCodeResultListener() {
            @Override
            public void onQRCodeFound(String qrCode) {
                // Tìm thấy QR từ Camera -> Trả kết quả về
                returnResult(qrCode);
            }

            @Override
            public void onScannerError(String error) {
                // Có thể Log lỗi nếu cần thiết
            }
        });

        // 3. Kiểm tra quyền và bắt đầu Camera
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA);
        }

        // 4. Sự kiện nút bấm
        btnPickGallery.setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        btnClose.setOnClickListener(v -> finish());
    }

    private void startCamera() {
        if (qrScannerHelper != null) {
            qrScannerHelper.startCamera();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (qrScannerHelper != null) {
            qrScannerHelper.stopCamera();
        }
    }

    // --- LOGIC XỬ LÝ ẢNH TỪ THƯ VIỆN (Static Image) ---
    private void processImageFromGallery(Uri imageUri) {
        try {
            // Tạo InputImage từ URI
            InputImage image = InputImage.fromFilePath(this, imageUri);

            // Sử dụng ML Kit Client trực tiếp để quét ảnh tĩnh
            BarcodeScanner scanner = BarcodeScanning.getClient();
            scanner.process(image)
                    .addOnSuccessListener(barcodes -> {
                        if (!barcodes.isEmpty()) {
                            // Lấy mã đầu tiên tìm thấy
                            Barcode barcode = barcodes.get(0);
                            String rawValue = barcode.getRawValue();
                            if (rawValue != null) {
                                returnResult(rawValue);
                            }
                        } else {
                            Toast.makeText(this, "Không tìm thấy mã QR trong ảnh này", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, "Lỗi xử lý ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show());

        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "Không thể đọc file ảnh", Toast.LENGTH_SHORT).show();
        }
    }

    // --- HÀM TRẢ KẾT QUẢ VỀ MÀN HÌNH GỌI NÓ ---
    private void returnResult(String scannedData) {
        if (scannedData != null && !scannedData.isEmpty()) {
            // Dừng camera
            if (qrScannerHelper != null) {
                qrScannerHelper.stopCamera();
            }

            // Gói dữ liệu vào Intent
            Intent resultIntent = new Intent();
            resultIntent.putExtra("SCANNED_ACCOUNT", scannedData); // Key định danh dữ liệu
            setResult(RESULT_OK, resultIntent);

            finish(); // Đóng màn hình quét
        }
    }
}