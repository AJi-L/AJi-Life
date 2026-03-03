package com.aji.life.ui.adct;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aji.life.R;
import com.aji.life.db.AppDatabase;
import com.aji.life.db.DiaryRecord;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

public class AdctRecordListActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private AdctRecordAdapter adapter;
    private List<DiaryRecord> displayRecords = new ArrayList<>();
    private final String formId = "aji_weekly_adct";
    private final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_adct_record_list);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        recyclerView = findViewById(R.id.rv_adct_records);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AdctRecordAdapter();
        recyclerView.setAdapter(adapter);

        loadData();
    }

    private void loadData() {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<DiaryRecord> allRecords = AppDatabase.getInstance(this).diaryRecordDao().getRecordsByFormId(formId);
            Collections.sort(allRecords, (o1, o2) -> o2.dateString.compareTo(o1.dateString)); // Descending

            displayRecords.clear();
            displayRecords.addAll(allRecords);

            runOnUiThread(() -> adapter.notifyDataSetChanged());
        });
    }

    class AdctRecordAdapter extends RecyclerView.Adapter<AdctRecordAdapter.ViewHolder> {
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_adct_record_row, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            DiaryRecord r = displayRecords.get(position);

            // Calculate and set week number
            try {
                Date date = sdf.parse(r.dateString);
                Calendar cal = Calendar.getInstance();
                if(date != null) cal.setTime(date);
                int year = cal.get(Calendar.YEAR);
                int week = cal.get(Calendar.WEEK_OF_YEAR);
                holder.tvWeek.setText(String.format(Locale.getDefault(), "%d-WK%d", year, week));
            } catch (ParseException e) {
                holder.tvWeek.setText("-");
            }

            try {
                Map<String, Object> map = new Gson().fromJson(r.contentJson, new TypeToken<Map<String, Object>>(){}.getType());
                Map<String, Object> data = (Map<String, Object>) map.get("data");

                float s1 = getScore(data, "adct_1_severity");
                float s2 = getScore(data, "adct_2_itch_days");
                float s3 = getScore(data, "adct_3_bothered");
                float s4 = getScore(data, "adct_4_sleep");
                float s5 = getScore(data, "adct_5_impact");
                float s6 = getScore(data, "adct_6_mood");
                float total = (s1 > -1 && s2 > -1 && s3 > -1 && s4 > -1 && s5 > -1 && s6 > -1) ? (s1+s2+s3+s4+s5+s6) : -1;

                setScoreText(holder.tvTotal, total, 24f);
                setScoreText(holder.tvS1, s1, 4f);
                setScoreText(holder.tvS2, s2, 4f);
                setScoreText(holder.tvS3, s3, 4f);
                setScoreText(holder.tvS4, s4, 4f);
                setScoreText(holder.tvS5, s5, 4f);
                setScoreText(holder.tvS6, s6, 4f);

            } catch (Exception ignored) {}
        }

        private float getScore(Map<String, Object> data, String key) {
            if (data.containsKey(key)) {
                try {
                    return Float.parseFloat(data.get(key).toString());
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
            return -1;
        }

        private void setScoreText(TextView tv, float score, float maxScore) {
            if (score == -1) {
                tv.setText("-");
                tv.setBackgroundColor(Color.TRANSPARENT);
                return;
            }
            tv.setText(String.valueOf((int)score));

            float normalized = score / maxScore;

            // ADCT: 分数越高越严重 (越红)
            int color;
            if (normalized <= 0.1) color = Color.parseColor("#C8E6C9"); // 浅绿 (良好)
            else if (normalized <= 0.3) color = Color.parseColor("#FFF9C4"); // 浅黄 (轻微)
            else if (normalized <= 0.6) color = Color.parseColor("#FFCCBC"); // 橙红 (中度)
            else color = Color.parseColor("#EF9A9A"); // 红色 (严重)

            // 为了让网格里的块变圆润，您可以动态设置圆角背景或者简单设置底色
            // 但如果用了 bg_table_cell(带有圆角)，直接 setBackgroundColor 会覆盖圆角。
            // 优雅的办法是修改 Drawable 的颜色，或者使用 GradientDrawable。
            // 简单处理：
            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setColor(color);
            gd.setCornerRadius(16f);
            tv.setBackground(gd);
        }

        @Override public int getItemCount() { return displayRecords.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvWeek, tvTotal, tvS1, tvS2, tvS3, tvS4, tvS5, tvS6;
            ViewHolder(View v) {
                super(v);
                tvWeek = v.findViewById(R.id.tv_row_week);
                tvTotal = v.findViewById(R.id.tv_row_total);
                tvS1 = v.findViewById(R.id.tv_row_s1);
                tvS2 = v.findViewById(R.id.tv_row_s2);
                tvS3 = v.findViewById(R.id.tv_row_s3);
                tvS4 = v.findViewById(R.id.tv_row_s4);
                tvS5 = v.findViewById(R.id.tv_row_s5);
                tvS6 = v.findViewById(R.id.tv_row_s6);
            }
        }
    }
}