package com.example.myapplication.model;

import com.google.firebase.Timestamp;

public class Transaction {
    private String senderId;
    private String receiverId;
    private String sourceAccount;
    private String receiverAccount;
    private String receiverName;
    private double amount;
    private String content;
    private Timestamp timestamp;
    private String type;
    private String bankName; // <-- MỚI: Tên ngân hàng

    public Transaction() { }

    // Getter & Setter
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

    public String getBankName() { return bankName; } // <-- MỚI
    public void setBankName(String bankName) { this.bankName = bankName; }
}