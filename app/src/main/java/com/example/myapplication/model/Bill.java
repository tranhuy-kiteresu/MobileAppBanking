package com.example.myapplication.model;

public class Bill {
    private String billCode;    // Mã hóa đơn (VD: DIEN-123)
    private String serviceType; // Loại dịch vụ (Điện, Nước...)
    private String provider;    // Nhà cung cấp (EVN, Sawaco...)
    private String customerName;// Tên khách hàng trên hóa đơn
    private double amount;      // Số tiền nợ
    private String status;      // Trạng thái: "unpaid" (chưa trả) hoặc "paid" (đã trả)

    public Bill() { } // Constructor rỗng cho Firebase

    public Bill(String billCode, String serviceType, String provider, String customerName, double amount, String status) {
        this.billCode = billCode;
        this.serviceType = serviceType;
        this.provider = provider;
        this.customerName = customerName;
        this.amount = amount;
        this.status = status;
    }

    // Getter & Setter
    public String getBillCode() { return billCode; }
    public void setBillCode(String billCode) { this.billCode = billCode; }

    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}