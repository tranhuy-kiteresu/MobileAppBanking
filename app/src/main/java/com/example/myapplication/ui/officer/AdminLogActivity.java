package com.example.myapplication.ui.officer;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.adapter.AdminLogAdapter;
import com.example.myapplication.model.AdminLog;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class AdminLogActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private AdminLogAdapter adapter;
    private List<AdminLog> logList;
    private ProgressBar progressBar;
    private ImageView btnBack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_log);

        recyclerView = findViewById(R.id.rvAdminLogs);
        progressBar = findViewById(R.id.progressBarLog);
        btnBack = findViewById(R.id.btnBackLog);

        logList = new ArrayList<>();
        adapter = new AdminLogAdapter(logList);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        btnBack.setOnClickListener(v -> finish());

        loadLogs();
    }

    private void loadLogs() {
        progressBar.setVisibility(View.VISIBLE);

        FirebaseFirestore.getInstance().collection("admin_logs")
                .orderBy("timestamp", Query.Direction.DESCENDING) // Sắp xếp mới nhất lên đầu
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    progressBar.setVisibility(View.GONE);
                    logList.clear();
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        AdminLog log = doc.toObject(AdminLog.class);
                        logList.add(log);
                    }
                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Lỗi tải log: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}