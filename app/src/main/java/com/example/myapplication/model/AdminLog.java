package com.example.myapplication.model;

import com.google.firebase.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Locale;

public class AdminLog {
    private String action;
    private String officerId;
    private String targetUserId;
    private String reason;
    private String details;
    private Timestamp timestamp;

    // 1. Constructor rỗng (Bắt buộc cho Firestore)
    public AdminLog() { }

    // 2. [QUAN TRỌNG] Constructor đầy đủ (Để AdminLogHelper sử dụng)
    public AdminLog(String action, String officerId, String targetUserId, String reason, String details) {
        this.action = action;
        this.officerId = officerId;
        this.targetUserId = targetUserId;
        this.reason = reason;
        this.details = details;
        this.timestamp = Timestamp.now(); // Tự động lấy giờ hiện tại khi tạo
    }

    // 3. Getters (Để lấy dữ liệu hiển thị)
    public String getAction() { return action; }
    public String getOfficerId() { return officerId; }
    public String getTargetUserId() { return targetUserId; }
    public String getReason() { return reason; }
    public String getDetails() { return details; }
    public Timestamp getTimestamp() { return timestamp; }

    // 4. [QUAN TRỌNG] Setters (Để Firestore có thể đọc dữ liệu vào Object)
    public void setAction(String action) { this.action = action; }
    public void setOfficerId(String officerId) { this.officerId = officerId; }
    public void setTargetUserId(String targetUserId) { this.targetUserId = targetUserId; }
    public void setReason(String reason) { this.reason = reason; }
    public void setDetails(String details) { this.details = details; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }

    // Helper hiển thị ngày đẹp
    public String getFormattedDate() {
        if (timestamp == null) return "N/A";
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault());
        return sdf.format(timestamp.toDate());
    }
}