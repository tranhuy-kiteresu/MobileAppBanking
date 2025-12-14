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

    public AdminLog() { } // Constructor rỗng bắt buộc cho Firestore

    // Getter
    public String getAction() { return action; }
    public String getOfficerId() { return officerId; }
    public String getTargetUserId() { return targetUserId; }
    public String getReason() { return reason; }
    public String getDetails() { return details; }
    public Timestamp getTimestamp() { return timestamp; }

    // Helper để hiển thị ngày giờ đẹp
    public String getFormattedDate() {
        if (timestamp == null) return "N/A";
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault());
        return sdf.format(timestamp.toDate());
    }
}