package com.example.myapplication.model;

import com.google.firebase.Timestamp;
import java.util.Map;

public class Request {
    private String requestId;
    private String userId;      // Người gửi yêu cầu
    private String userName;    // Tên người gửi (Để hiển thị nhanh cho Officer)
    private String userPhone;   // [BỔ SUNG] SĐT người gửi (để hiển thị nhanh)

    // Loại yêu cầu: "LOAN_CREATE" (Vay) hoặc "EDIT_PROFILE" (Sửa hồ sơ)
    private String type;

    // Trạng thái: "pending" (Chờ), "approved" (Duyệt), "rejected" (Từ chối)
    private String status;

    private Timestamp createdAt;
    private Timestamp processedAt; // [GIỮ LẠI] Ngày được duyệt/từ chối

    // Lý do từ chối / Ghi chú của nhân viên
    private String officerNote;    // [GIỮ LẠI]

    // --- QUAN TRỌNG: Dữ liệu động ---
    // Chứa bất cứ thứ gì cần duyệt (Map<String, Object>)
    // Ví dụ: Số tiền vay, kỳ hạn, hoặc thông tin profile mới
    private Map<String, Object> data; // [GIỮ NGUYÊN TÊN BIẾN LÀ DATA]

    public Request() { }

    // [CẬP NHẬT CONSTRUCTOR] Thêm tham số userPhone vào đây
    public Request(String requestId, String userId, String userName, String userPhone, String type, Map<String, Object> data) {
        this.requestId = requestId;
        this.userId = userId;
        this.userName = userName;
        this.userPhone = userPhone; // Gán SĐT vào biến
        this.type = type;
        this.data = data;
        this.status = "pending";
        this.createdAt = Timestamp.now();
    }

    // --- Getter & Setter ---
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    // [BỔ SUNG GETTER/SETTER CHO PHONE]
    public String getUserPhone() { return userPhone; }
    public void setUserPhone(String userPhone) { this.userPhone = userPhone; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public Timestamp getProcessedAt() { return processedAt; }
    public void setProcessedAt(Timestamp processedAt) { this.processedAt = processedAt; }

    public String getOfficerNote() { return officerNote; }
    public void setOfficerNote(String officerNote) { this.officerNote = officerNote; }

    public Map<String, Object> getData() { return data; }
    public void setData(Map<String, Object> data) { this.data = data; }
}