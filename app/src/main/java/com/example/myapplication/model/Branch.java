package com.example.myapplication.model;

public class Branch {
    private String id;
    private String name;        // Tên chi nhánh (VD: CN Quận 7)
    private String address;     // Địa chỉ
    private String phoneNumber; // Số điện thoại liên hệ
    private String workingHours; // Giờ làm việc (VD: 8:00 - 17:00)
    private double latitude;
    private double longitude;

    public Branch() { }

    public Branch(String id, String name, String address, String phoneNumber, String workingHours, double latitude, double longitude) {
        this.id = id;
        this.name = name;
        this.address = address;
        this.phoneNumber = phoneNumber;
        this.workingHours = workingHours;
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

    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }

    public String getWorkingHours() { return workingHours; }
    public void setWorkingHours(String workingHours) { this.workingHours = workingHours; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
}