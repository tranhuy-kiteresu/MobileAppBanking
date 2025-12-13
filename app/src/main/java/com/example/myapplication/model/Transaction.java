package com.example.myapplication.model;

import com.google.firebase.Timestamp;

public class Transaction {
    // ID của giao dịch (thường trùng với Document ID)
    private String transactionId;

    // Thông tin người gửi/nhận
    private String senderId;
    private String receiverId;
    private String sourceAccount;   // Số TK nguồn
    private String receiverAccount; // Số TK đích
    private String receiverName;    // Tên người nhận

    // Chi tiết giao dịch
    private double amount;          // Số tiền
    private String content;         // Nội dung
    private Timestamp timestamp;    // Thời gian
    private String type;            // Loại: transfer, deposit, saving_deposit...
    private String bankName;        // Ngân hàng thụ hưởng

    // =================================================================
    // 1. CONSTRUCTOR RỖNG (BẮT BUỘC ĐỂ KHÔNG BỊ CRASH)
    // =================================================================
    public Transaction() {
        // Firebase cần cái này để khởi tạo object
    }

    // =================================================================
    // 2. CONSTRUCTOR ĐẦY ĐỦ (Để tạo giao dịch mới)
    // =================================================================
    public Transaction(String transactionId, String sourceAccount, String receiverAccount,
                       double amount, String content, Timestamp timestamp, String type) {
        this.transactionId = transactionId;
        this.sourceAccount = sourceAccount;
        this.receiverAccount = receiverAccount;
        this.amount = amount;
        this.content = content;
        this.timestamp = timestamp;
        this.type = type;

        // Mặc định các trường chưa có
        this.bankName = "NOVA BANK";
        this.receiverName = "Unknown";
    }

    // Constructor mở rộng (Full options - Dùng cho Saving/Transfer)
    public Transaction(String transactionId, String sourceAccount, String receiverAccount,
                       double amount, String content, Timestamp timestamp, String type,
                       String bankName, String senderId, String receiverId, String receiverName) {
        this.transactionId = transactionId;
        this.sourceAccount = sourceAccount;
        this.receiverAccount = receiverAccount;
        this.amount = amount;
        this.content = content;
        this.timestamp = timestamp;
        this.type = type;
        this.bankName = bankName;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.receiverName = receiverName;
    }

    // =================================================================
    // 3. GETTER & SETTER (ĐẦY ĐỦ)
    // =================================================================

    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public String getSenderId() { return senderId; }
    public void setSenderId(String senderId) { this.senderId = senderId; }

    public String getReceiverId() { return receiverId; }
    public void setReceiverId(String receiverId) { this.receiverId = receiverId; }

    public String getSourceAccount() { return sourceAccount; }
    public void setSourceAccount(String sourceAccount) { this.sourceAccount = sourceAccount; }

    public String getReceiverAccount() { return receiverAccount; }
    public void setReceiverAccount(String receiverAccount) { this.receiverAccount = receiverAccount; }

    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }

    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public Timestamp getTimestamp() { return timestamp; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
}