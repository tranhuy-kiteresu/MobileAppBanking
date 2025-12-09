package com.example.myapplication.ui.customer;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.myapplication.R;

public class PaymentWebViewActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payment_web_view);

        String url = getIntent().getStringExtra("PAYMENT_URL");

        WebView webView = findViewById(R.id.webView);
        webView.getSettings().setJavaScriptEnabled(true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);

                // Kiểm tra nếu URL là trang Return do mình định nghĩa
                if (url.contains("vnpay_return")) {
                    if (url.contains("vnp_ResponseCode=00")) {
                        // 00 là Mã thành công
                        Intent resultIntent = new Intent();
                        resultIntent.putExtra("RESULT", "SUCCESS");
                        setResult(RESULT_OK, resultIntent);
                        finish();
                    } else {
                        // Các mã khác là thất bại/hủy
                        Toast.makeText(PaymentWebViewActivity.this, "Giao dịch thất bại", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                }
            }
        });

        webView.loadUrl(url);
    }
}