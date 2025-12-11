package com.example.myapplication.utils;

import android.util.Log;
import com.example.myapplication.model.Atm;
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
}