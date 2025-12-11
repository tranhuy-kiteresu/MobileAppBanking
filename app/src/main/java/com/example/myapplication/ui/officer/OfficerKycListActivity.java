package com.example.myapplication.ui.officer;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class OfficerKycListActivity extends AppCompatActivity {

    private RecyclerView rvRequests;
    private ProgressBar progressBar;
    private TextView tvEmpty;
    private List<User> requestList;
    private RequestAdapter adapter;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_kyc_list);

        db = FirebaseFirestore.getInstance();
        rvRequests = findViewById(R.id.rvRequests);
        progressBar = findViewById(R.id.progressBar);
        tvEmpty = findViewById(R.id.tvEmpty);

        requestList = new ArrayList<>();
        adapter = new RequestAdapter(requestList);
        rvRequests.setLayoutManager(new LinearLayoutManager(this));
        rvRequests.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadPendingRequests(); // Load lại khi quay về (để cập nhật danh sách đã duyệt)
    }

    private void loadPendingRequests() {
        progressBar.setVisibility(View.VISIBLE);
        // Lọc những user có trạng thái là "submitted_for_review"
        db.collection("users")
                .whereEqualTo("kycStatus", "submitted_for_review")
                .get()
                .addOnSuccessListener(snapshots -> {
                    progressBar.setVisibility(View.GONE);
                    requestList.clear();
                    if (snapshots.isEmpty()) {
                        tvEmpty.setVisibility(View.VISIBLE);
                    } else {
                        tvEmpty.setVisibility(View.GONE);
                        for (QueryDocumentSnapshot doc : snapshots) {
                            User u = doc.toObject(User.class);
                            if (u.getUid() == null) u.setUid(doc.getId());
                            requestList.add(u);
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

            // Hiển thị ngày tạo (hoặc ngày nộp nếu có field đó)
            if (user.getCreatedAt() != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
                holder.tvTime.setText("Ngày tạo: " + sdf.format(user.getCreatedAt().toDate()));
            }

            holder.itemView.setOnClickListener(v -> {
                // Chuyển sang màn hình Review
                Intent intent = new Intent(OfficerKycListActivity.this, OfficerKycReviewActivity.class);
                intent.putExtra("uid", user.getUid());
                startActivity(intent);
            });
        }

        @Override public int getItemCount() { return list.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvTime;
            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvRequesterName);
                tvTime = itemView.findViewById(R.id.tvRequesterTime);
            }
        }
    }
}