package com.example.myapplication.ui.officer;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.myapplication.R;
import com.example.myapplication.adapter.CustomerAdapter;
import com.example.myapplication.model.User;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.util.ArrayList;
import java.util.List;

public class OfficerCustomerListActivity extends AppCompatActivity {
    CustomerAdapter adapter;
    List<User> list = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_customer_list);

        RecyclerView rv = findViewById(R.id.rvCustomers);
        SearchView sv = findViewById(R.id.searchView);
        View pb = findViewById(R.id.progressBar);

        adapter = new CustomerAdapter(list, user -> {
            Intent i = new Intent(this, OfficerCustomerDetailActivity.class);
            i.putExtra("uid", user.getUid());
            startActivity(i);
        });
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        pb.setVisibility(View.VISIBLE);
        FirebaseFirestore.getInstance().collection("users").whereEqualTo("role", "customer").get()
                .addOnSuccessListener(snap -> {
                    pb.setVisibility(View.GONE);
                    list.clear();
                    for (QueryDocumentSnapshot d : snap) list.add(d.toObject(User.class));
                    adapter.update(list);
                });

        sv.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            public boolean onQueryTextSubmit(String q) { return false; }
            public boolean onQueryTextChange(String n) { adapter.filter(n); return true; }
        });
    }

    // Refresh list when coming back from detail edit
    @Override protected void onResume() {
        super.onResume();
        // Bạn có thể gọi lại load data ở đây nếu muốn list cập nhật ngay khi back về
    }
}