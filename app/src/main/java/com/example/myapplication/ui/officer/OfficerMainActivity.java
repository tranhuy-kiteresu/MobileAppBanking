package com.example.myapplication.ui.officer;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.example.myapplication.ui.auth.LoginActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class OfficerMainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_main);

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        // Setup Views
        TextView tvName = findViewById(R.id.tvOfficerName);
        CardView btnCreate = findViewById(R.id.cardCreateCustomer);
        CardView btnList = findViewById(R.id.cardManageCustomers);
        CardView btnRates = findViewById(R.id.cardManageRates);
        CardView btnEkycApproval = findViewById(R.id.cardEkycApproval);
        Button btnLogout = findViewById(R.id.btnLogoutOfficer);


        // Load info
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            db.collection("users").document(FirebaseAuth.getInstance().getUid()).get()
                    .addOnSuccessListener(doc -> {
                        User u = doc.toObject(User.class);
                        if (u != null) tvName.setText("Xin chào, " + u.getFullName());
                    });
        }

        // Actions
        btnCreate.setOnClickListener(v -> startActivity(new Intent(this, OfficerCreateCustomerActivity.class)));
        btnList.setOnClickListener(v -> startActivity(new Intent(this, OfficerCustomerListActivity.class)));
        btnRates.setOnClickListener(v -> startActivity(new Intent(this, OfficerManageRatesActivity.class)));
        btnEkycApproval.setOnClickListener(v -> startActivity(new Intent(this, OfficerKycListActivity.class)));

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }
}