package com.example.myapplication.ui.customer;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.utils.MoneyUtils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class InvoiceActivity extends AppCompatActivity {

    private TextView tvAmount, tvFee, tvDate, tvTransId, tvSource, tvReceiver, tvContent;
    private Button btnHome;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invoice);

        // 1. Ánh xạ View
        tvAmount = findViewById(R.id.tvAmount);
        tvFee = findViewById(R.id.tvFee); // Mới
        tvDate = findViewById(R.id.tvDate);
        tvTransId = findViewById(R.id.tvTransId);
        tvSource = findViewById(R.id.tvSource);
        tvReceiver = findViewById(R.id.tvReceiver);
        tvContent = findViewById(R.id.tvContent);
        btnHome = findViewById(R.id.btnHome);

        // 2. Nhận dữ liệu từ Intent
        Intent intent = getIntent();
        double amount = intent.getDoubleExtra("AMOUNT", 0);
        double fee = intent.getDoubleExtra("FEE", 0); // Nhận phí
        String source = intent.getStringExtra("SOURCE");
        String receiver = intent.getStringExtra("RECEIVER");
        String content = intent.getStringExtra("CONTENT");
        String transId = intent.getStringExtra("TRANS_ID");
        long timestamp = intent.getLongExtra("TIME", System.currentTimeMillis());

        // 3. Hiển thị dữ liệu
        tvAmount.setText(MoneyUtils.formatVND(amount));

        // Logic hiển thị phí
        if (fee > 0) {
            tvFee.setText(MoneyUtils.formatVND(fee));
            tvFee.setTextColor(Color.parseColor("#757575")); // Màu xám thường
        } else {
            tvFee.setText("Miễn phí");
            tvFee.setTextColor(Color.parseColor("#4CAF50")); // Màu xanh lá
        }

        tvSource.setText(source);
        tvReceiver.setText(receiver);
        tvContent.setText(content);

        if (transId == null) transId = "TRX" + System.currentTimeMillis();
        tvTransId.setText(transId);

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
        tvDate.setText(sdf.format(new Date(timestamp)));

        // 4. Về trang chủ
        btnHome.setOnClickListener(v -> {
            Intent homeIntent = new Intent(InvoiceActivity.this, CustomerMainActivity.class);
            homeIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(homeIntent);
            finish();
        });
    }
}