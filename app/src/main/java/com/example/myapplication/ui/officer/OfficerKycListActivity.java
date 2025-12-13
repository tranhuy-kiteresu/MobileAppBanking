package com.example.myapplication.ui.officer;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class OfficerKycListActivity extends AppCompatActivity {

    private TabLayout tabLayout;
    private RecyclerView rvRequests;
    private ProgressBar progressBar;
    private TextView tvEmpty;

    private List<User> userList;
    private RequestAdapter adapter;
    private FirebaseFirestore db;

    // Mặc định load tab đầu tiên
    private String currentStatus = "submitted_for_review";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_kyc_list);

        db = FirebaseFirestore.getInstance();

        tabLayout = findViewById(R.id.tabLayout);
        rvRequests = findViewById(R.id.rvRequests);
        progressBar = findViewById(R.id.progressBar);
        tvEmpty = findViewById(R.id.tvEmpty);

        userList = new ArrayList<>();
        adapter = new RequestAdapter(userList);
        rvRequests.setLayoutManager(new LinearLayoutManager(this));
        rvRequests.setAdapter(adapter);

        // Bắt sự kiện chọn Tab
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                switch (tab.getPosition()) {
                    case 0: currentStatus = "submitted_for_review"; break;
                    case 1: currentStatus = "verified"; break;
                    case 2: currentStatus = "rejected"; break;
                }
                loadDataByStatus(currentStatus);
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        // [ĐÃ SỬA 1] Xóa dòng loadDataByStatus ở đây để tránh gọi 2 lần (vì onResume sẽ tự gọi)
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadDataByStatus(currentStatus);
    }

    private void loadDataByStatus(String status) {
        progressBar.setVisibility(View.VISIBLE);

        // [ĐÃ SỬA 2] Không xóa list ở đây nữa (tránh xóa nhầm khi mạng lag)
        // userList.clear();

        adapter.notifyDataSetChanged();

        db.collection("users")
                .whereEqualTo("kycStatus", status)
                .get()
                .addOnSuccessListener(snapshots -> {
                    progressBar.setVisibility(View.GONE);

                    // [QUAN TRỌNG] Xóa sạch dữ liệu cũ TẠI ĐÂY trước khi nạp mới
                    userList.clear();

                    if (snapshots.isEmpty()) {
                        tvEmpty.setVisibility(View.VISIBLE);
                    } else {
                        tvEmpty.setVisibility(View.GONE);
                        for (QueryDocumentSnapshot doc : snapshots) {
                            User u = doc.toObject(User.class);
                            if (u.getUid() == null) u.setUid(doc.getId());
                            userList.add(u);
                        }
                    }
                    adapter.notifyDataSetChanged();
                });
    }

    // --- Inner Adapter ---
    class RequestAdapter extends RecyclerView.Adapter<RequestAdapter.ViewHolder> {
        List<User> list;
        public RequestAdapter(List<User> list) { this.list = list; }

        @NonNull @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_kyc_request, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            User user = list.get(position);
            holder.tvName.setText(user.getFullName());

            if ("submitted_for_review".equals(user.getKycStatus())) {
                holder.tvStatus.setText("CHỜ DUYỆT");
                holder.tvStatus.setTextColor(getColor(android.R.color.holo_orange_dark));
                holder.imgIcon.setImageResource(android.R.drawable.ic_popup_reminder);
            } else if ("verified".equals(user.getKycStatus())) {
                holder.tvStatus.setText("ĐÃ DUYỆT");
                holder.tvStatus.setTextColor(getColor(android.R.color.holo_green_dark));
                holder.imgIcon.setImageResource(android.R.drawable.checkbox_on_background);
            } else {
                holder.tvStatus.setText("TỪ CHỐI");
                holder.tvStatus.setTextColor(getColor(android.R.color.holo_red_dark));
                holder.imgIcon.setImageResource(android.R.drawable.ic_delete);
            }

            if (user.getCreatedAt() != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
                holder.tvTime.setText(sdf.format(user.getCreatedAt().toDate()));
            } else {
                holder.tvTime.setText("Thời gian: N/A");
            }

            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(OfficerKycListActivity.this, OfficerKycReviewActivity.class);
                intent.putExtra("uid", user.getUid());
                // Nếu không phải đang chờ duyệt thì coi là lịch sử -> Ẩn nút
                boolean isHistory = !user.getKycStatus().equals("submitted_for_review");
                intent.putExtra("is_history", isHistory);
                startActivity(intent);
            });
        }

        @Override public int getItemCount() { return list.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvTime, tvStatus;
            ImageView imgIcon;
            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvRequesterName);
                tvTime = itemView.findViewById(R.id.tvRequesterTime);
                tvStatus = itemView.findViewById(R.id.tvStatus);
                imgIcon = itemView.findViewById(R.id.imgStatusIcon);
            }
        }
    }
}