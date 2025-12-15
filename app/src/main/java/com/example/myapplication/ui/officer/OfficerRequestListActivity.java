package com.example.myapplication.ui.officer;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.model.Request;
import com.example.myapplication.utils.MoneyUtils;
import com.example.myapplication.utils.PhoneUtils; // [MỚI] Import Utils
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class OfficerRequestListActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private TextView tvEmpty;
    private FirebaseFirestore db;
    private List<Request> requestList;
    private OfficerRequestAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_request_list);

        db = FirebaseFirestore.getInstance();
        recyclerView = findViewById(R.id.rvOfficerRequests);
        tvEmpty = findViewById(R.id.tvEmptyList);

        requestList = new ArrayList<>();
        adapter = new OfficerRequestAdapter(requestList);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadPendingRequests();
    }

    private void loadPendingRequests() {
        db.collection("requests")
                .whereEqualTo("status", "pending")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(snapshots -> {
                    requestList.clear();
                    if (snapshots.isEmpty()) {
                        tvEmpty.setVisibility(View.VISIBLE);
                    } else {
                        tvEmpty.setVisibility(View.GONE);
                        for (QueryDocumentSnapshot doc : snapshots) {
                            Request req = doc.toObject(Request.class);
                            requestList.add(req);
                        }
                    }
                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi tải dữ liệu: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    // --- ADAPTER ---
    class OfficerRequestAdapter extends RecyclerView.Adapter<OfficerRequestAdapter.ViewHolder> {
        List<Request> list;

        public OfficerRequestAdapter(List<Request> list) { this.list = list; }

        @NonNull @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_request, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Request req = list.get(position);

            // [HIỂN THỊ 1] Tên - SĐT (Dùng PhoneUtils)
            String name = req.getUserName() != null ? req.getUserName() : "Khách hàng";
            String phone = PhoneUtils.formatToDisplay(req.getUserPhone());

            // Kết quả: "Nguyễn Văn A - 0912345678"
            holder.tvName.setText(name + " - " + phone);

            // [HIỂN THỊ 2] Ngày giờ tạo
            if (req.getCreatedAt() != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault());
                holder.tvTime.setText(sdf.format(req.getCreatedAt().toDate()));
            }

            // [HIỂN THỊ 3] Loại yêu cầu & Số tiền (nếu có)
            Map<String, Object> data = req.getData(); // Lưu ý: Dùng getData() theo Model bạn gửi

            if ("LOAN_CREATE".equals(req.getType())) {
                holder.imgIcon.setImageResource(android.R.drawable.ic_menu_agenda);
                holder.imgIcon.setColorFilter(getColor(android.R.color.holo_blue_dark));

                if (data != null && data.containsKey("amount")) {
                    double amount = Double.parseDouble(String.valueOf(data.get("amount")));
                    holder.tvDesc.setText("Xin vay: " + MoneyUtils.formatVND(amount));
                } else {
                    holder.tvDesc.setText("Xin vay vốn ngân hàng");
                }

            } else if ("PROFILE_UPDATE".equals(req.getType())) {
                holder.imgIcon.setImageResource(android.R.drawable.ic_menu_myplaces);
                holder.imgIcon.setColorFilter(getColor(android.R.color.holo_orange_dark));
                holder.tvDesc.setText("Yêu cầu cập nhật thông tin");
            } else {
                holder.tvDesc.setText("Yêu cầu khác");
            }

            // Sự kiện Click -> Chuyển sang màn hình Chi tiết
            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(OfficerRequestListActivity.this, OfficerRequestDetailActivity.class);
                intent.putExtra("request_id", req.getRequestId());
                startActivity(intent);
            });
        }

        @Override public int getItemCount() { return list.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvDesc, tvTime;
            ImageView imgIcon;
            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvUserName);
                tvDesc = itemView.findViewById(R.id.tvRequestDesc);
                tvTime = itemView.findViewById(R.id.tvTime);
                imgIcon = itemView.findViewById(R.id.imgTypeIcon);
            }
        }
    }
}