package com.aji.life.ui.main;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;

import com.aji.life.R;
import com.aji.life.ui.adct.AdctHistoryActivity;
import com.aji.life.ui.health.HealthHistoryActivity;
import com.aji.life.ui.success.SuccessHistoryActivity;
// import com.aji.life.ui.success.SuccessHistoryActivity; // 导入你的成功日记历史类

public class HistoryFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_history, container, false);

        CardView btnHealth = view.findViewById(R.id.card_history_health);
        CardView btnAdct = view.findViewById(R.id.card_history_adct);
        CardView btnSuccess = view.findViewById(R.id.card_history_success);

        btnHealth.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), HealthHistoryActivity.class);
            intent.putExtra("FORM_ID", "aji_daily_log");
            startActivity(intent);
        });

        btnAdct.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), AdctHistoryActivity.class);
            intent.putExtra("FORM_ID", "aji_weekly_adct");
            startActivity(intent);
        });

        btnSuccess.setOnClickListener(v -> {
             Intent intent = new Intent(getActivity(), SuccessHistoryActivity.class);
             startActivity(intent);
        });

        return view;
    }
}