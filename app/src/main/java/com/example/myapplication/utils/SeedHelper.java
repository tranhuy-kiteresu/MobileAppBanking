package com.example.myapplication.utils;

import android.util.Log;
import com.example.myapplication.model.Atm;
import com.example.myapplication.model.Branch;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.List;

public class SeedHelper {

    public static void seedAtmsToFirebase() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        List<Atm> atmList = new ArrayList<>();

        // 1. ATM tại ĐH Tôn Đức Thắng (Trụ sở chính)
        atmList.add(new Atm("ATM001", "ATM TDTU - Cổng Chính", "19 Nguyễn Hữu Thọ, Tân Phong, Q7",
                50000000, "active", 10.732668, 106.699764));

        // 2. ATM tại Lotte Mart Quận 7
        atmList.add(new Atm("ATM002", "ATM Lotte Mart Q7", "469 Nguyễn Hữu Thọ, Tân Hưng, Q7",
                45000000, "active", 10.738421, 106.701358));

        // 3. ATM tại SC VivoCity
        atmList.add(new Atm("ATM003", "ATM SC VivoCity", "1058 Nguyễn Văn Linh, Tân Phong, Q7",
                80000000, "active", 10.729606, 106.705623));

        // 4. ATM tại Crescent Mall (Hồ Bán Nguyệt)
        atmList.add(new Atm("ATM004", "ATM Crescent Mall", "101 Tôn Dật Tiên, Tân Phú, Q7",
                60000000, "active", 10.729224, 106.719688));

        // 5. ATM tại RMIT University
        atmList.add(new Atm("ATM005", "ATM RMIT Nam Sài Gòn", "702 Nguyễn Văn Linh, Tân Hưng, Q7",
                30000000, "maintenance", 10.729150, 106.695844)); // Cây này đang bảo trì (để test logic)

        // 6. ATM Chung cư Sunrise City
        atmList.add(new Atm("ATM006", "ATM Sunrise City", "23 Nguyễn Hữu Thọ, Tân Hưng, Q7",
                90000000, "active", 10.736029, 106.700591));

        // 7. ATM Bệnh viện FV (Pháp Việt)
        atmList.add(new Atm("ATM007", "ATM Bệnh viện FV", "6 Nguyễn Lương Bằng, Tân Phú, Q7",
                55000000, "active", 10.733718, 106.718501));

        // 8. ATM Big C Nguyễn Thị Thập
        atmList.add(new Atm("ATM008", "ATM Big C Quận 7", "99 Nguyễn Thị Thập, Tân Phú, Q7",
                40000000, "active", 10.738982, 106.726241));

        // 9. ATM Eco Green Saigon
        atmList.add(new Atm("ATM009", "ATM Eco Green", "39B Nguyễn Văn Linh, Tân Thuận Tây, Q7",
                25000000, "active", 10.748375, 106.721455));

        // 10. ATM Chợ Tân Mỹ
        atmList.add(new Atm("ATM010", "ATM Chợ Tân Mỹ", "Đường Tân Mỹ, Tân Phú, Q7",
                35000000, "active", 10.736780, 106.714300));

        // Vòng lặp đẩy lên Firebase
        for (Atm atm : atmList) {
            // Dùng .document(atm.getId()).set(atm) để lấy đúng ID mình đặt làm Document ID luôn
            db.collection("atms").document(atm.getId())
                    .set(atm)
                    .addOnSuccessListener(aVoid -> Log.d("Seed", "Đã thêm thành công: " + atm.getName()))
                    .addOnFailureListener(e -> Log.e("Seed", "Lỗi thêm: " + atm.getName()));
        }
    }
    public static void seedBranchesToFirebase() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        List<Branch> branchList = new ArrayList<>();

        // 1. Chi nhánh Nam Sài Gòn (Gần TDTU)
        // Cũ: 10.732668, 106.699764 (Trùng ATM001)
        // Mới: Dời nhẹ sang phải một chút
        branchList.add(new Branch("BR001", "CN Nam Sài Gòn",
                "19 Nguyễn Hữu Thọ, Tân Phong, Q7",
                "028 3775 5035", "08:00 - 17:00",
                10.732750, 106.699850));

        // 2. Chi nhánh Phú Mỹ Hưng (Khu tài chính - VivoCity)
        // Cũ: 10.729606, 106.705623 (Trùng ATM003)
        // Mới: Dời lên trên một chút
        branchList.add(new Branch("BR002", "CN Phú Mỹ Hưng",
                "801 Nguyễn Văn Linh, Tân Phú, Q7",
                "028 5411 2233", "08:00 - 16:30",
                10.729750, 106.705750));

        // 3. PGD Huỳnh Tấn Phát (Khu dân cư đông đúc)
        // Vị trí này không trùng ATM nào trong list cũ, giữ nguyên hoặc chỉnh nhẹ cho đẹp
        branchList.add(new Branch("BR003", "PGD Huỳnh Tấn Phát",
                "458 Huỳnh Tấn Phát, Bình Thuận, Q7",
                "028 3872 1234", "08:00 - 17:00",
                10.743892, 106.732451));

        // 4. PGD Him Lam (Khu Sunrise City)
        // Cũ: 10.736029, 106.700591 (Trùng ATM006)
        // Mới: Dời xuống dưới một chút
        branchList.add(new Branch("BR004", "PGD Him Lam",
                "27 Nguyễn Hữu Thọ, Tân Hưng, Q7",
                "028 3622 9988", "08:00 - 17:00",
                10.735950, 106.700450));

        // 5. PGD Crescent Mall
        // Cũ: 10.729224, 106.719688 (Trùng ATM004)
        // Mới: Dời sang trái một chút
        branchList.add(new Branch("BR005", "PGD Crescent Mall",
                "101 Tôn Dật Tiên, Tân Phú, Q7",
                "028 5413 8899", "09:00 - 18:00",
                10.729350, 106.719550));

        // Đẩy lên collection "branches"
        for (Branch br : branchList) {
            db.collection("branches").document(br.getId())
                    .set(br)
                    .addOnSuccessListener(aVoid -> Log.d("Seed", "Đã thêm Chi nhánh: " + br.getName()))
                    .addOnFailureListener(e -> Log.e("Seed", "Lỗi thêm Chi nhánh: " + br.getName()));
        }
    }
    public static void seedBillsToFirebase() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        List<com.example.myapplication.model.Bill> bills = new ArrayList<>();

        // 1. Hóa đơn Điện (Chưa thanh toán)
        bills.add(new com.example.myapplication.model.Bill(
                "EVN-112233", "Điện lực (EVN)", "EVN TP.HCM",
                "Nguyễn Văn A", 450000, "unpaid"));

        // 2. Hóa đơn Nước (Chưa thanh toán)
        bills.add(new com.example.myapplication.model.Bill(
                "WA-998877", "Nước sạch", "Sawaco",
                "Trần Thị B", 120000, "unpaid"));

        // 3. Hóa đơn Internet (Đã thanh toán - để test logic báo lỗi)
        bills.add(new com.example.myapplication.model.Bill(
                "NET-555666", "Internet / TV", "FPT Telecom",
                "Lê Văn C", 220000, "paid"));

        // 4. Vé máy bay
        bills.add(new com.example.myapplication.model.Bill(
                "VJ-FLY123", "Vé máy bay", "Vietjet Air",
                "Phạm Văn D", 1500000, "unpaid"));

        for (com.example.myapplication.model.Bill bill : bills) {
            // Dùng billCode làm Document ID để dễ tìm kiếm
            db.collection("bills").document(bill.getBillCode()).set(bill);
        }
    }
}