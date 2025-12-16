package com.example.myapplication.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import com.example.myapplication.R;
import com.example.myapplication.ui.customer.CustomerMainActivity; // Import Activity muốn mở khi bấm vào

import java.util.Random;

public class NotificationHelper {

    // [QUAN TRỌNG] Đổi ID khác cái cũ (thêm _v2) để Android reset lại cài đặt ưu tiên
    private static final String CHANNEL_ID = "balance_fluctuation_channel_high_priority";
    private static final String CHANNEL_NAME = "Biến động số dư (Nổi)";
    private static final String CHANNEL_DESC = "Thông báo quan trọng về tiền";

    public static void showBalanceNotification(Context context, String title, String message) {

        // 1. Tạo Channel với độ ưu tiên CAO (High Importance)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // [SỬA] Đổi thành IMPORTANCE_HIGH để có Heads-up Notification
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(CHANNEL_DESC);
            channel.enableVibration(true); // Bật rung để gây chú ý

            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }

        // Tạo Intent để khi bấm vào thông báo thì mở lại App
        Intent intent = new Intent(context, CustomerMainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE);

        // 2. Tạo thông báo với Priority MAX/HIGH
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(message)
                // [SỬA] Đổi thành PRIORITY_MAX hoặc HIGH
                .setPriority(NotificationCompat.PRIORITY_MAX)
                // [SỬA] Thêm dòng này để kích hoạt rung/âm thanh mặc định -> Kích hoạt Heads-up
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(pendingIntent) // Bấm vào thì mở app
                .setAutoCancel(true);

        // 3. Hiển thị
        try {
            NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
            notificationManager.notify(new Random().nextInt(), builder.build());
        } catch (SecurityException e) {
            e.printStackTrace();
        }
    }
}