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
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class HistoryActivity extends AppCompatActivity {

    private RecyclerView rvHistory;
    private ProgressBar progressBar;
    private TextView tvEmpty;

    private FirebaseFirestore db;
    private String myUid;
    private List<Transaction> transactionList;
    private TransactionAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            myUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            finish(); return;
        }

        transactionList = new ArrayList<>();
        rvHistory = findViewById(R.id.rvHistory);
        progressBar = findViewById(R.id.progressBar);
        tvEmpty = findViewById(R.id.tvEmpty);

        rvHistory.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TransactionAdapter(transactionList, myUid);
        rvHistory.setAdapter(adapter);

        loadFullHistory();
    }

    private void loadFullHistory() {
        progressBar.setVisibility(View.VISIBLE);
        transactionList.clear();

        // Query 1: Lấy các giao dịch mình GỬI (sắp xếp theo thời gian)
        Task<QuerySnapshot> taskSent = db.collection("transactions")
                .whereEqualTo("senderId", myUid)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get();

        // Query 2: Lấy các giao dịch mình NHẬN (sắp xếp theo thời gian)
        Task<QuerySnapshot> taskReceived = db.collection("transactions")
                .whereEqualTo("receiverId", myUid)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get();

        // Chạy song song cả 2 task
        Tasks.whenAllSuccess(taskSent, taskReceived)
                .addOnSuccessListener(results -> {
                    progressBar.setVisibility(View.GONE);

                    // Lấy kết quả Query 1
                    QuerySnapshot sentSnapshot = (QuerySnapshot) results.get(0);
                    for (QueryDocumentSnapshot doc : sentSnapshot) {
                        transactionList.add(doc.toObject(Transaction.class));
                    }

                    // Lấy kết quả Query 2
                    QuerySnapshot receivedSnapshot = (QuerySnapshot) results.get(1);
                    for (QueryDocumentSnapshot doc : receivedSnapshot) {
                        transactionList.add(doc.toObject(Transaction.class));
                    }

                    // Sắp xếp lại tổng thể (Mới nhất lên đầu)
                    Collections.sort(transactionList, (t1, t2) -> {
                        if (t1.getTimestamp() == null || t2.getTimestamp() == null) return 0;
                        return t2.getTimestamp().compareTo(t1.getTimestamp());
                    });

                    // Hiển thị
                    if (transactionList.isEmpty()) {
                        tvEmpty.setVisibility(View.VISIBLE);
                    } else {
                        tvEmpty.setVisibility(View.GONE);
                    }
                    adapter.notifyDataSetChanged();

                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    Log.e("HISTORY", "Lỗi: " + e.getMessage());
                    // Lưu ý: Nếu lỗi do chưa tạo Index, nó sẽ hiện link trong Logcat
                    // Bạn cần copy link đó paste vào trình duyệt để tạo Index cho CẢ 2 query
                    Toast.makeText(this, "Cần tạo Index trên Firebase Console!", Toast.LENGTH_LONG).show();
                });
    }
}