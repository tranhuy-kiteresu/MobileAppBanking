package com.example.myapplication.utils;

import com.example.myapplication.model.AdminLog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class AdminLogHelper {

    // Hàm static để gọi ở bất kỳ đâu
    public static void saveLog(String action, String targetUserId, String reason, String details) {
        // Lấy ID của nhân viên đang đăng nhập
        String officerId = FirebaseAuth.getInstance().getCurrentUser() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getUid()
                : "SYSTEM";

        // Tạo đối tượng Log (Nhớ cập nhật Constructor trong AdminLog như đã bàn)
        AdminLog log = new AdminLog(action, officerId, targetUserId, reason, details);

        // Ghi vào Firestore (Không cần chờ kết quả để tránh chặn UI)
        FirebaseFirestore.getInstance().collection("admin_logs").add(log);
    }
}