package com.example.myapplication.utils;

public class PhoneUtils {
    // Chuyển 09xx -> +849xx (Lưu Database)
    public static String formatToDatabase(String phone) {
        if (phone == null || phone.isEmpty()) return "";
        String cleanPhone = phone.trim().replaceAll("\\s+", "");
        if (cleanPhone.startsWith("0")) return "+84" + cleanPhone.substring(1);
        if (cleanPhone.startsWith("84")) return "+" + cleanPhone;
        if (!cleanPhone.startsWith("+")) return "+84" + cleanPhone;
        return cleanPhone;
    }

    // Chuyển +849xx -> 09xx (Hiển thị)
    public static String formatToDisplay(String phone) {
        if (phone == null || phone.isEmpty()) return "Chưa cập nhật";
        if (phone.startsWith("+84")) return "0" + phone.substring(3);
        return phone;
    }
}