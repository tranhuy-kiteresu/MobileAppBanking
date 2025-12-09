package com.example.myapplication.model;

public class Account {
    private String accountNumber;
    private String ownerId; // UID của người sở hữu (liên kết với bảng users)
    private String type;    // "checking" (thanh toán), "saving" (tiết kiệm), "mortgage" (vay)
    private double balance;

    // --- Các trường dành riêng (Optional) ---
    // Dành cho Saving: Lãi suất đã chốt khi mở sổ
    private double appliedInterestRate;

    // Dành cho Mortgage: Số tiền phải trả hàng tháng
    private double monthlyPayment;

    // BẮT BUỘC: Constructor rỗng cho Firestore
    public Account() { }

    // Constructor dùng khi tạo tài khoản mới (thường dùng cho Checking)
    public Account(String accountNumber, String ownerId, String type, double balance) {
        this.accountNumber = accountNumber;
        this.ownerId = ownerId;
        this.type = type;
        this.balance = balance;

        // Mặc định các trường kia bằng 0
        this.appliedInterestRate = 0;
        this.monthlyPayment = 0;
    }

    // Constructor đầy đủ (dùng cho Saving/Mortgage sau này)
    public Account(String accountNumber, String ownerId, String type, double balance, double appliedInterestRate, double monthlyPayment) {
        this.accountNumber = accountNumber;
        this.ownerId = ownerId;
        this.type = type;
        this.balance = balance;
        this.appliedInterestRate = appliedInterestRate;
        this.monthlyPayment = monthlyPayment;
    }

    // --- Getter và Setter ---
    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }

    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public double getBalance() { return balance; }
    public void setBalance(double balance) { this.balance = balance; }

    public double getAppliedInterestRate() { return appliedInterestRate; }
    public void setAppliedInterestRate(double appliedInterestRate) { this.appliedInterestRate = appliedInterestRate; }

    public double getMonthlyPayment() { return monthlyPayment; }
    public void setMonthlyPayment(double monthlyPayment) { this.monthlyPayment = monthlyPayment; }
}