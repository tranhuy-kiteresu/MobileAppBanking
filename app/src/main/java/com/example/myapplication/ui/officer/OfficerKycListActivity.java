package com.example.myapplication.ui.officer;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.model.Request;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.MoneyUtils;
import com.example.myapplication.utils.PhoneUtils;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class OfficerKycListActivity extends AppCompatActivity {

    private TabLayout tabLayout;
    private Spinner spinnerFilter;
    private RecyclerView rvRequests;
    private ProgressBar progressBar;
    private TextView tvEmpty;

    private List<Object> mixedList;
    private MixedRequestAdapter adapter;
    private FirebaseFirestore db;

    private String currentStatus = "pending";
    private String currentType = "ALL";

    // [FIX QUAN TRỌNG] Biến cờ để chặn Spinner tự load lần đầu
    private boolean isSpinnerInitial = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_kyc_list);

        db = FirebaseFirestore.getInstance();

        tabLayout = findViewById(R.id.tabLayout);
        spinnerFilter = findViewById(R.id.spinnerFilterType);
        rvRequests = findViewById(R.id.rvRequests);
        progressBar = findViewById(R.id.progressBar);
        tvEmpty = findViewById(R.id.tvEmpty);

        setupRecyclerView();
        setupSpinner();
        setupTabLayout();
    }

    private void setupSpinner() {
        String[] filters = {"Tất cả yêu cầu", "Mở tài khoản (KYC)", "Duyệt vay vốn", "Sửa hồ sơ"};
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, filters);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFilter.setAdapter(spinnerAdapter);

        spinnerFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                // [FIX LỖI TRÙNG LẶP]
                // Lần đầu tiên chạy, ta bỏ qua không gọi loadData() ở đây
                // Vì onResume() phía dưới đã gọi rồi.
                if (isSpinnerInitial) {
                    isSpinnerInitial = false;
                    return;
                }

                switch (position) {
                    case 0: currentType = "ALL"; break;
                    case 1: currentType = "KYC"; break;
                    case 2: currentType = "LOAN"; break;
                    case 3: currentType = "PROFILE"; break;
                }
                loadData();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void setupRecyclerView() {
        mixedList = new ArrayList<>();
        adapter = new MixedRequestAdapter(mixedList);
        rvRequests.setLayoutManager(new LinearLayoutManager(this));
        rvRequests.setAdapter(adapter);
    }

    private void setupTabLayout() {
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                switch (tab.getPosition()) {
                    case 0: currentStatus = "pending"; break;
                    case 1: currentStatus = "approved"; break;
                    case 2: currentStatus = "rejected"; break;
                }
                loadData();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Đây là nơi duy nhất tải dữ liệu khi màn hình vừa hiện lên
        // Đảm bảo khi bạn duyệt xong (Back từ màn hình chi tiết về), danh sách sẽ tự reload
        loadData();
    }

    private void loadData() {
        progressBar.setVisibility(View.VISIBLE);

        // [FIX AN TOÀN] Clear list ngay lập tức để tránh append đuôi
        mixedList.clear();
        adapter.notifyDataSetChanged();
        tvEmpty.setVisibility(View.GONE);

        String userStatusTarget;
        if (currentStatus.equals("pending")) userStatusTarget = "submitted_for_review";
        else if (currentStatus.equals("approved")) userStatusTarget = "verified";
        else userStatusTarget = "rejected";

        if (currentType.equals("ALL") || currentType.equals("KYC")) {
            db.collection("users")
                    .whereEqualTo("kycStatus", userStatusTarget)
                    .get()
                    .addOnSuccessListener(userSnapshots -> {
                        for (QueryDocumentSnapshot doc : userSnapshots) {
                            User u = doc.toObject(User.class);
                            if (u.getUid() == null) u.setUid(doc.getId());

                            // [FIX CỰC ĐOAN] Kiểm tra thủ công xem trong list đã có User này chưa
                            // (Phòng trường hợp mạng lag khiến 2 luồng chạy đè lên nhau)
                            boolean exists = false;
                            for (Object obj : mixedList) {
                                if (obj instanceof User && ((User)obj).getUid().equals(u.getUid())) {
                                    exists = true; break;
                                }
                            }
                            if (!exists) mixedList.add(u);
                        }

                        if (currentType.equals("ALL")) {
                            loadRequestsFromDB();
                        } else {
                            finishLoading();
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (currentType.equals("ALL")) loadRequestsFromDB();
                        else finishLoading();
                    });
        } else {
            loadRequestsFromDB();
        }
    }

    private void loadRequestsFromDB() {
        Query query = db.collection("requests")
                .whereEqualTo("status", currentStatus)
                .orderBy("createdAt", Query.Direction.DESCENDING);

        if (currentType.equals("LOAN")) {
            query = query.whereEqualTo("type", "LOAN_CREATE");
        } else if (currentType.equals("PROFILE")) {
            query = query.whereEqualTo("type", "PROFILE_UPDATE");
        }

        query.get().addOnSuccessListener(reqSnapshots -> {
            for (QueryDocumentSnapshot doc : reqSnapshots) {
                Request req = doc.toObject(Request.class);

                // [GIỮ LẠI LOGIC LỌC]
                String type = req.getType();
                if (type == null) type = "";
                type = type.toUpperCase();

                Map<String, Object> data = req.getData();
                boolean isKycData = data != null && (data.containsKey("idCardUrl") || data.containsKey("faceUrl"));

                if (currentType.equals("ALL") && (type.contains("KYC") || isKycData)) {
                    continue;
                }

                mixedList.add(req);
            }
            finishLoading();
        }).addOnFailureListener(e -> {
            Toast.makeText(this, "Lỗi tải Request: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            finishLoading();
        });
    }

    private void finishLoading() {
        progressBar.setVisibility(View.GONE);
        if (mixedList.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
        }
        adapter.notifyDataSetChanged();
    }

    // --- ADAPTER (Giữ nguyên không đổi) ---
    class MixedRequestAdapter extends RecyclerView.Adapter<MixedRequestAdapter.ViewHolder> {
        List<Object> list;
        public MixedRequestAdapter(List<Object> list) { this.list = list; }

        @NonNull @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_kyc_request, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Object item = list.get(position);

            if (item instanceof User) {
                User user = (User) item;
                String phone = PhoneUtils.formatToDisplay(user.getPhoneNumber());
                holder.tvName.setText(user.getFullName() + "\n" + phone);
                holder.tvDesc.setText("Mở tài khoản (KYC)");
                holder.imgIcon.setImageResource(android.R.drawable.ic_menu_camera);
                holder.imgIcon.setColorFilter(getColor(android.R.color.holo_green_dark));

                if (user.getCreatedAt() != null) {
                    SimpleDateFormat sdf = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
                    holder.tvTime.setText(sdf.format(user.getCreatedAt().toDate()));
                }

                holder.itemView.setOnClickListener(v -> {
                    Intent intent = new Intent(OfficerKycListActivity.this, OfficerKycReviewActivity.class);
                    intent.putExtra("uid", user.getUid());
                    intent.putExtra("is_history", !currentStatus.equals("pending"));
                    startActivity(intent);
                });

            } else if (item instanceof Request) {
                Request req = (Request) item;
                String name = req.getUserName() != null ? req.getUserName() : "Khách hàng";
                String phone = PhoneUtils.formatToDisplay(req.getUserPhone());
                holder.tvName.setText(name + "\n" + phone);

                if ("LOAN_CREATE".equals(req.getType())) {
                    Map<String, Object> data = req.getData();
                    if (data != null && data.containsKey("amount")) {
                        double amount = Double.parseDouble(String.valueOf(data.get("amount")));
                        holder.tvDesc.setText("Vay: " + MoneyUtils.formatVND(amount));
                    } else {
                        holder.tvDesc.setText("Vay vốn");
                    }
                    holder.imgIcon.setImageResource(android.R.drawable.ic_menu_agenda);
                    holder.imgIcon.setColorFilter(getColor(android.R.color.holo_blue_dark));

                } else if ("PROFILE_UPDATE".equals(req.getType())) {
                    holder.tvDesc.setText("Sửa hồ sơ");
                    holder.imgIcon.setImageResource(android.R.drawable.ic_menu_myplaces);
                    holder.imgIcon.setColorFilter(getColor(android.R.color.holo_orange_dark));
                } else {
                    holder.tvDesc.setText(req.getType());
                }

                if (req.getCreatedAt() != null) {
                    SimpleDateFormat sdf = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
                    holder.tvTime.setText(sdf.format(req.getCreatedAt().toDate()));
                }

                holder.itemView.setOnClickListener(v -> {
                    Intent intent = new Intent(OfficerKycListActivity.this, OfficerRequestDetailActivity.class);
                    intent.putExtra("request_id", req.getRequestId());
                    startActivity(intent);
                });
            }
        }

        @Override public int getItemCount() { return list.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvTime, tvDesc;
            ImageView imgIcon;
            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvRequesterName);
                tvTime = itemView.findViewById(R.id.tvRequesterTime);
                tvDesc = itemView.findViewById(R.id.tvStatus);
                imgIcon = itemView.findViewById(R.id.imgStatusIcon);
            }
        }
    }
}