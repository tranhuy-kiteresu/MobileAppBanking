package com.example.myapplication.utils;

public class VnPayConfig {
    // Thông tin Sandbox (Thay bằng của bạn)
    public static final String vnp_TmnCode = "MZLQXW8C"; // Ví dụ: 2QXUI4J4
    public static final String vnp_HashSecret = "RB8S0VHCEE8ZKMF59AQFKC2UEGKD5OCP"; // Ví dụ: 20 ký tự loằng ngoằng
    public static final String vnp_Url = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";

    // URL này dùng để VNPay redirect về sau khi thanh toán.
    // Trong môi trường Web thật thì cần Server, nhưng ở đây ta dùng để bắt sự kiện trong WebView.
    public static final String vnp_ReturnUrl = "http://localhost/vnpay_return";
}