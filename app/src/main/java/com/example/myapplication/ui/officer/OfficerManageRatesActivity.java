package com.example.myapplication.ui.officer;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.myapplication.R;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public class OfficerManageRatesActivity extends AppCompatActivity {
    EditText e3, e6, e12;
    FirebaseFirestore db;

    @SuppressLint("MissingInflatedId")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_officer_manage_rates);
        db = FirebaseFirestore.getInstance();
        e3 = findViewById(R.id.etRate3Month); e6 = findViewById(R.id.etRate6Month); e12 = findViewById(R.id.etRate12Month);

        db.collection("system_config").document("interest_rates").get().addOnSuccessListener(d -> {
            if (d.exists()) {
                e3.setText(String.valueOf(d.getDouble("term_3_months") * 100));
                e6.setText(String.valueOf(d.getDouble("term_6_months") * 100));
                e12.setText(String.valueOf(d.getDouble("term_12_months") * 100));
            }
        });

        findViewById(R.id.btnUpdateRates).setOnClickListener(v -> {
            Map<String, Object> m = new HashMap<>();
            m.put("term_3_months", Double.parseDouble(e3.getText().toString()) / 100);
            m.put("term_6_months", Double.parseDouble(e6.getText().toString()) / 100);
            m.put("term_12_months", Double.parseDouble(e12.getText().toString()) / 100);
            db.collection("system_config").document("interest_rates").set(m)
                    .addOnSuccessListener(x -> { Toast.makeText(this, "Xong!", Toast.LENGTH_SHORT).show(); finish(); });
        });
    }
}