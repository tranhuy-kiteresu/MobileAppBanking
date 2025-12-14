package com.example.myapplication.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import com.example.myapplication.R;
import java.util.Random;

public class NotificationHelper {

    private static final String CHANNEL_ID = "balance_fluctuation_channel";
    private static final String CHANNEL_NAME = "Biến động số dư";
    private static final String CHANNEL_DESC = "Thông báo khi tài khoản có thay đổi tiền";

    public static void showBalanceNotification(Context context, String title, String message) {
        // 1. Tạo Channel (Bắt buộc cho Android 8.0+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription(CHANNEL_DESC);
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }

        // 2. Tạo thông báo
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info) // Icon của thông báo
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true); // Bấm vào tự tắt

        // 3. Hiển thị (Cần check quyền ở Activity rồi mới gọi hàm này)
        try {
            NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
            // Dùng ID ngẫu nhiên để không bị đè thông báo cũ
            notificationManager.notify(new Random().nextInt(), builder.build());
        } catch (SecurityException e) {
            e.printStackTrace();
        }
    }
}