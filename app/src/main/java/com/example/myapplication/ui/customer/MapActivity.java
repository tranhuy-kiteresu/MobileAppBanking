package com.example.myapplication.ui.customer;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.example.myapplication.R;
import com.example.myapplication.model.Atm;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

public class MapActivity extends AppCompatActivity implements OnMapReadyCallback {

    private GoogleMap mMap;
    private FirebaseFirestore db;
    private FusedLocationProviderClient fusedLocationClient;
    private Location lastLocation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map);

        db = FirebaseFirestore.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        // Khởi tạo Map Fragment
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;

        // 1. Cấu hình UI bản đồ
        mMap.getUiSettings().setZoomControlsEnabled(true);
        mMap.getUiSettings().setCompassEnabled(true);

        // 2. Bật định vị "My Location" (Chấm xanh)
        enableMyLocation();

        // 3. Tải danh sách ATM từ Firebase
        loadAtmsFromFirestore();
        loadBranchesFromFirestore();

        // 4. Sự kiện click vào Marker (ATM) -> Dẫn đường
        mMap.setOnInfoWindowClickListener(marker -> {
            // Lấy tọa độ đích
            LatLng position = marker.getPosition();

            // Mở Google Maps thật để chỉ đường (Shortest Path)
            String uri = "google.navigation:q=" + position.latitude + "," + position.longitude + "&mode=l"; // mode=l là xe máy/đi bộ
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
            intent.setPackage("com.google.android.apps.maps");

            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(intent);
            } else {
                Toast.makeText(this, "Vui lòng cài Google Maps", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void enableMyLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            // Xin quyền nếu chưa có
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
            return;
        }

        mMap.setMyLocationEnabled(true);

        // Di chuyển camera đến vị trí hiện tại của user
        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                lastLocation = location;
                LatLng currentLatLng = new LatLng(location.getLatitude(), location.getLongitude());
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, 15));
            }
        });
    }

    private void loadAtmsFromFirestore() {
        db.collection("atms").whereEqualTo("status", "active").get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        Atm atm = doc.toObject(Atm.class);

                        // Kiểm tra nếu có tọa độ thì mới vẽ
                        if (atm.getLatitude() != 0 && atm.getLongitude() != 0) {
                            LatLng atmLoc = new LatLng(atm.getLatitude(), atm.getLongitude());

                            // Tạo Marker
                            mMap.addMarker(new MarkerOptions()
                                    .position(atmLoc)
                                    .title(atm.getName()) // Tên ATM (VD: ATM Tôn Đức Thắng)
                                    .snippet("Bấm để chỉ đường") // Dòng phụ
                                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))); // Màu đỏ
                        }
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi tải ATM: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
    private void loadBranchesFromFirestore() {
        // Lưu ý: Branch trong SeedHelper không có field "status", nên ta lấy tất cả
        db.collection("branches").get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        // Đảm bảo bạn đã có model Branch tương tự Atm
                        // Nếu báo đỏ chữ Branch, nhớ nhấn Alt+Enter để import
                        com.example.myapplication.model.Branch branch = doc.toObject(com.example.myapplication.model.Branch.class);

                        if (branch.getLatitude() != 0 && branch.getLongitude() != 0) {
                            LatLng branchLoc = new LatLng(branch.getLatitude(), branch.getLongitude());

                            mMap.addMarker(new MarkerOptions()
                                    .position(branchLoc)
                                    .title(branch.getName()) // VD: CN Nam Sài Gòn
                                    .snippet("Giờ làm: " + branch.getWorkingHours()) // Hiển thị giờ làm việc
                                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE))); // [QUAN TRỌNG] Màu Xanh để khác ATM
                        }
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi tải Chi nhánh: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    // Xử lý kết quả xin quyền
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 1) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableMyLocation();
            } else {
                Toast.makeText(this, "Cần quyền vị trí để tìm ATM gần nhất", Toast.LENGTH_SHORT).show();
            }
        }
    }
}