package com.example.myapplication.utils;

import java.text.NumberFormat;
import java.util.Locale;

public class MoneyUtils {
    public static String formatVND(double amount) {
        Locale localeVN = new Locale("vi", "VN");
        NumberFormat currencyVN = NumberFormat.getCurrencyInstance(localeVN);
        return currencyVN.format(amount);
    }
}