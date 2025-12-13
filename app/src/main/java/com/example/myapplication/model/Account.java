package com.example.myapplication.model;

import com.google.firebase.Timestamp;

public class Account {
    private String accountNumber;
    private String ownerId;
    private String type;    // "checking", "saving", "mortgage"
    private double balance;

    // --- Các trường cũ ---
    private double appliedInterestRate;
    private double monthlyPayment;
    private int term; // Kỳ hạn (tháng)
    private Timestamp maturityDate; // Ngày đáo hạn

    // --- [QUAN TRỌNG] Trường trạng thái (active/closed) ---
    private String status;

    // --- Các trường cho trả lãi định kỳ ---
    private String interestPaymentType; // "end_of_term" hoặc "monthly"
    private Timestamp lastInterestDate; // Ngày trả lãi gần nhất

    // Constructor rỗng (Bắt buộc cho Firestore)
    public Account() { }

    // Constructor cho Checking (Tài khoản thanh toán)
    public Account(String accountNumber, String ownerId, String type, double balance) {
        this.accountNumber = accountNumber;
        this.ownerId = ownerId;
        this.type = type;
        this.balance = balance;
        this.status = "active"; // Mặc định là active
    }

    // Constructor đầy đủ cho Savings (Sổ tiết kiệm)
    public Account(String accountNumber, String ownerId, String type, double balance,
                   double appliedInterestRate, double monthlyPayment, int term, Timestamp maturityDate,
                   String interestPaymentType, Timestamp lastInterestDate) {
        this.accountNumber = accountNumber;
        this.ownerId = ownerId;
        this.type = type;
        this.balance = balance;
        this.appliedInterestRate = appliedInterestRate;
        this.monthlyPayment = monthlyPayment;
        this.term = term;
        this.maturityDate = maturityDate;
        this.interestPaymentType = interestPaymentType;
        this.lastInterestDate = lastInterestDate;

        // [QUAN TRỌNG] Gán mặc định trạng thái là active khi mở sổ mới
        this.status = "active";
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

    public int getTerm() { return term; }
    public void setTerm(int term) { this.term = term; }

    public Timestamp getMaturityDate() { return maturityDate; }
    public void setMaturityDate(Timestamp maturityDate) { this.maturityDate = maturityDate; }

    public String getInterestPaymentType() { return interestPaymentType; }
    public void setInterestPaymentType(String interestPaymentType) { this.interestPaymentType = interestPaymentType; }

    public Timestamp getLastInterestDate() { return lastInterestDate; }
    public void setLastInterestDate(Timestamp lastInterestDate) { this.lastInterestDate = lastInterestDate; }

    // [QUAN TRỌNG] Getter Setter cho Status
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    // Helper function
    public boolean isMonthlyInterest() {
        return "monthly".equals(interestPaymentType);
    }
}