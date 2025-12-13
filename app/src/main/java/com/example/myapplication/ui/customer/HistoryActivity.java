package com.example.myapplication.ui.customer;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.adapter.TransactionAdapter;
import com.example.myapplication.model.Transaction;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class HistoryActivity extends AppCompatActivity {

    private RecyclerView rvHistory;
    private ProgressBar progressBar;
    private TextView tvEmpty;

    private FirebaseFirestore db;
    private String myUid;

    // Danh sách hiển thị chính thức
    private List<Transaction> displayList;
    private TransactionAdapter adapter;

    // Danh sách tạm để hứng dữ liệu realtime
    private List<Transaction> sentList = new ArrayList<>();
    private List<Transaction> receivedList = new ArrayList<>();

    private ListenerRegistration sentListener;
    private ListenerRegistration receivedListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            myUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            Toast.makeText(this, "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        db = FirebaseFirestore.getInstance();
        displayList = new ArrayList<>();

        rvHistory = findViewById(R.id.rvHistory);
        progressBar = findViewById(R.id.progressBar);
        tvEmpty = findViewById(R.id.tvEmpty);

        rvHistory.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TransactionAdapter(displayList, myUid);
        rvHistory.setAdapter(adapter);

        startRealtimeListeners();
    }

    private void startRealtimeListeners() {
        progressBar.setVisibility(View.VISIBLE);

        // 1. Query Giao dịch GỬI ĐI
        sentListener = db.collection("transactions")
                .whereEqualTo("senderId", myUid)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.e("History", "Lỗi Sent: " + error.getMessage());
                        return;
                    }
                    if (value != null) {
                        sentList.clear();
                        for (var doc : value) {
                            sentList.add(doc.toObject(Transaction.class));
                        }
                        mergeAndDisplay();
                    }
                });

        // 2. Query Giao dịch NHẬN VỀ
        receivedListener = db.collection("transactions")
                .whereEqualTo("receiverId", myUid)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.e("History", "Lỗi Received: " + error.getMessage());
                        return;
                    }
                    if (value != null) {
                        receivedList.clear();
                        for (var doc : value) {
                            receivedList.add(doc.toObject(Transaction.class));
                        }
                        mergeAndDisplay();
                    }
                });
    }

    // --- HÀM HỢP NHẤT VÀ LỌC TRÙNG (ĐÃ SỬA) ---
    private void mergeAndDisplay() {
        displayList.clear();

        // Sử dụng Set để kiểm tra trùng lặp dựa trên TransactionID
        Set<String> addedIds = new HashSet<>();
        List<Transaction> tempMerged = new ArrayList<>();

        // Thêm danh sách Gửi
        for (Transaction t : sentList) {
            // Nếu ID chưa có trong Set thì thêm vào
            if (addedIds.add(t.getTransactionId())) {
                tempMerged.add(t);
            }
        }

        // Thêm danh sách Nhận
        for (Transaction t : receivedList) {
            // Nếu ID chưa có trong Set thì thêm vào (tránh trùng nếu tự chuyển cho mình)
            if (addedIds.add(t.getTransactionId())) {
                tempMerged.add(t);
            }
        }

        displayList.addAll(tempMerged);

        // Sắp xếp lại theo thời gian (Mới nhất lên đầu)
        Collections.sort(displayList, (t1, t2) -> {
            if (t1.getTimestamp() == null || t2.getTimestamp() == null) return 0;
            return t2.getTimestamp().compareTo(t1.getTimestamp());
        });

        if (displayList.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
        }

        progressBar.setVisibility(View.GONE);
        adapter.notifyDataSetChanged();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (sentListener != null) sentListener.remove();
        if (receivedListener != null) receivedListener.remove();
    }
}