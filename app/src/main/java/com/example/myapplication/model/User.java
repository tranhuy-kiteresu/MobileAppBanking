package com.example.myapplication.model;

import com.google.firebase.Timestamp;

public class User {
    private String uid;
    private String fullName;
    private String email;
    private String phoneNumber;
    private String role;
    private Timestamp createdAt;

    // --- eKYC ---
    private String idCardUrl;
    private String faceUrl;
    private String kycStatus; // "pending", "verified", "rejected"
    private String rejectionReason;

    // --- Bảo mật ---
    private String pin;

    // --- [MỚI] THÔNG TIN CÁ NHÂN CHI TIẾT ---
    private String gender;           // "Nam", "Nữ", "Khác"
    private String identityNumber;   // CCCD/CMND
    private String dateOfBirth;      // dd/MM/yyyy
    private String permanentAddress; // Hộ khẩu thường trú
    private String currentAddress;   // Chỗ ở hiện tại
    private String jobTitle;         // Nghề nghiệp
    private double monthlyIncome;    // Thu nhập hàng tháng

    public User() { }

    public User(String uid, String fullName, String email, String phoneNumber, String role, Timestamp createdAt) {
        this.uid = uid;
        this.fullName = fullName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.role = role;
        this.createdAt = createdAt;
        this.kycStatus = "pending";
        this.pin = null;
        this.rejectionReason = null;

        // Khởi tạo mặc định
        this.gender = "";
        this.identityNumber = "";
        this.dateOfBirth = "";
        this.permanentAddress = "";
        this.currentAddress = "";
        this.jobTitle = "";
        this.monthlyIncome = 0;
    }

    // --- Getter & Setter ---
    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public String getIdCardUrl() { return idCardUrl; }
    public void setIdCardUrl(String idCardUrl) { this.idCardUrl = idCardUrl; }

    public String getFaceUrl() { return faceUrl; }
    public void setFaceUrl(String faceUrl) { this.faceUrl = faceUrl; }

    public String getKycStatus() { return kycStatus; }
    public void setKycStatus(String kycStatus) { this.kycStatus = kycStatus; }

    public String getPin() { return pin; }
    public void setPin(String pin) { this.pin = pin; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    // --- Getter & Setter cho Thông tin cá nhân ---
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public String getIdentityNumber() { return identityNumber; }
    public void setIdentityNumber(String identityNumber) { this.identityNumber = identityNumber; }

    public String getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(String dateOfBirth) { this.dateOfBirth = dateOfBirth; }

    public String getPermanentAddress() { return permanentAddress; }
    public void setPermanentAddress(String permanentAddress) { this.permanentAddress = permanentAddress; }

    public String getCurrentAddress() { return currentAddress; }
    public void setCurrentAddress(String currentAddress) { this.currentAddress = currentAddress; }

    public String getJobTitle() { return jobTitle; }
    public void setJobTitle(String jobTitle) { this.jobTitle = jobTitle; }

    public double getMonthlyIncome() { return monthlyIncome; }
    public void setMonthlyIncome(double monthlyIncome) { this.monthlyIncome = monthlyIncome; }
}