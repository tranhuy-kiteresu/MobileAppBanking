package com.example.myapplication.ui.officer;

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
        // Chỉ lấy những yêu cầu đang CHỜ (pending)
        // Sắp xếp theo ngày tạo mới nhất lên đầu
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

            // 1. Hiển thị Tên người gửi
            holder.tvName.setText(req.getUserName() != null ? req.getUserName() : "Khách hàng (ID: " + req.getUserId() + ")");

            // 2. Hiển thị thời gian
            if (req.getCreatedAt() != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault());
                holder.tvTime.setText(sdf.format(req.getCreatedAt().toDate()));
            }

            // 3. Hiển thị Loại yêu cầu & Mô tả tóm tắt
            Map<String, Object> data = req.getData();

            if ("LOAN_CREATE".equals(req.getType())) {
                // Là yêu cầu VAY
                holder.imgIcon.setImageResource(android.R.drawable.ic_menu_agenda); // Icon sổ sách
                holder.imgIcon.setColorFilter(getColor(android.R.color.holo_blue_dark));

                if (data != null && data.containsKey("amount")) {
                    double amount = Double.parseDouble(String.valueOf(data.get("amount")));
                    holder.tvDesc.setText("Xin vay: " + MoneyUtils.formatVND(amount));
                } else {
                    holder.tvDesc.setText("Xin vay vốn ngân hàng");
                }

            } else if ("PROFILE_UPDATE".equals(req.getType())) {
                // Là yêu cầu SỬA HỒ SƠ
                holder.imgIcon.setImageResource(android.R.drawable.ic_menu_myplaces); // Icon người/địa điểm
                holder.imgIcon.setColorFilter(getColor(android.R.color.holo_orange_dark));

                holder.tvDesc.setText("Yêu cầu cập nhật thông tin cá nhân");
            } else {
                holder.tvDesc.setText("Yêu cầu khác");
            }

            // 4. Sự kiện Click (Sẽ làm ở Bước sau)
            holder.itemView.setOnClickListener(v -> {
                // TODO: Chuyển sang màn hình Chi tiết duyệt (OfficerRequestDetailActivity)
                Toast.makeText(OfficerRequestListActivity.this, "Sắp có: Màn hình duyệt chi tiết", Toast.LENGTH_SHORT).show();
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