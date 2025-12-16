package com.example.myapplication.ui.customer; // Nhớ sửa package cho đúng

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.example.myapplication.R;

import java.util.ArrayList;
import java.util.List;

public class PinConfirmDialog extends DialogFragment {

    private StringBuilder currentPin = new StringBuilder();
    private List<View> dots = new ArrayList<>();
    private OnPinListener listener;

    // Interface để gửi kết quả về Activity cha
    public interface OnPinListener {
        void onPinEntered(String pin);
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        try {
            listener = (OnPinListener) context;
        } catch (ClassCastException e) {
            // Nếu Activity không implement interface thì thôi, xử lý sau
        }
    }

    // Phương thức set listener thủ công nếu gọi từ Fragment khác
    public void setListener(OnPinListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.dialog_pin_confirm, container, false);

        // Làm nền trong suốt để bo góc đẹp
        if (getDialog() != null && getDialog().getWindow() != null) {
            getDialog().getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            getDialog().getWindow().requestFeature(Window.FEATURE_NO_TITLE);
        }

        initViews(view);
        return view;
    }

    private void initViews(View view) {
        // Ánh xạ các chấm tròn
        dots.add(view.findViewById(R.id.dot1));
        dots.add(view.findViewById(R.id.dot2));
        dots.add(view.findViewById(R.id.dot3));
        dots.add(view.findViewById(R.id.dot4));
        dots.add(view.findViewById(R.id.dot5));
        dots.add(view.findViewById(R.id.dot6));

        // Ánh xạ các nút số
        int[] buttonIds = {R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3, R.id.btn4,
                R.id.btn5, R.id.btn6, R.id.btn7, R.id.btn8, R.id.btn9};

        for (int id : buttonIds) {
            TextView btn = view.findViewById(id);
            btn.setOnClickListener(v -> onNumberClick(btn.getText().toString()));
        }

        // Nút xóa
        view.findViewById(R.id.btnDelete).setOnClickListener(v -> onDeleteClick());

        // Nút hủy
        view.findViewById(R.id.btnCancelPin).setOnClickListener(v -> dismiss());
    }

    private void onNumberClick(String number) {
        if (currentPin.length() < 6) {
            currentPin.append(number);
            updateDots();

            // Nếu đủ 6 số thì gửi kết quả đi
            if (currentPin.length() == 6) {
                if (listener != null) {
                    listener.onPinEntered(currentPin.toString());
                }
                dismiss(); // Đóng dialog
            }
        }
    }

    private void onDeleteClick() {
        if (currentPin.length() > 0) {
            currentPin.deleteCharAt(currentPin.length() - 1);
            updateDots();
        }
    }

    private void updateDots() {
        for (int i = 0; i < dots.size(); i++) {
            if (i < currentPin.length()) {
                dots.get(i).setBackgroundResource(R.drawable.bg_dot_on); // Màu xanh
            } else {
                dots.get(i).setBackgroundResource(R.drawable.bg_dot_off); // Màu xám
            }
        }
    }
}