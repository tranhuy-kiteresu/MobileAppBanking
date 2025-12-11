package com.example.myapplication.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.example.myapplication.utils.PhoneUtils;
import java.util.ArrayList;
import java.util.List;

public class CustomerAdapter extends RecyclerView.Adapter<CustomerAdapter.VH> {
    List<User> list, display;
    Listener listener;

    public interface Listener { void onClick(User u); }
    public CustomerAdapter(List<User> l, Listener lis) { list = l; display = new ArrayList<>(l); listener = lis; }

    public void filter(String txt) {
        display.clear();
        if (txt.isEmpty()) display.addAll(list);
        else for (User u : list)
            if (u.getFullName().toLowerCase().contains(txt.toLowerCase()) || u.getPhoneNumber().contains(txt))
                display.add(u);
        notifyDataSetChanged();
    }
    public void update(List<User> l) { list = new ArrayList<>(l); filter(""); }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_customer_officer, p, false));
    }
    @Override public void onBindViewHolder(@NonNull VH h, int i) {
        User u = display.get(i);
        h.tvName.setText(u.getFullName());
        h.tvInfo.setText(PhoneUtils.formatToDisplay(u.getPhoneNumber()));
        h.itemView.setOnClickListener(v -> listener.onClick(u));
    }
    @Override public int getItemCount() { return display.size(); }
    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvInfo;
        VH(View v) { super(v); tvName = v.findViewById(R.id.tvCustomerName); tvInfo = v.findViewById(R.id.tvCustomerInfo); }
    }
}