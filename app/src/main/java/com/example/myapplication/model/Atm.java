package com.example.myapplication.model;

public class Atm {
    private String id;              // Mã máy (VD: ATM001)
    private String name;            // Tên gợi nhớ (VD: ATM Tôn Đức Thắng)
    private String address;         // Địa chỉ đặt máy
    private double currentBalance;  // Số tiền mặt hiện có trong máy
    private String status;          // "active", "maintenance", "out_of_service"
    private double latitude;  // Vĩ độ (VD: 10.7769)
    private double longitude; // Kinh độ (VD: 106.7009)
    public Atm() { }

    public Atm(String id, String name, String address, double currentBalance, String status, double latitude, double longitude) {
        this.id = id;
        this.name = name;
        this.address = address;
        this.currentBalance = currentBalance;
        this.status = status;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    // Getter & Setter
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public double getCurrentBalance() { return currentBalance; }
    public void setCurrentBalance(double currentBalance) { this.currentBalance = currentBalance; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

}