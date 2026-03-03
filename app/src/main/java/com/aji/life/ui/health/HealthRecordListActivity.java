package com.aji.life.ui.health;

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
import com.google.android.material.tabs.TabLayout;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

public class HealthRecordListActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private HealthRecordAdapter adapter;
    private List<DiaryRecord> allRecords = new ArrayList<>();
    private List<DiaryRecord> displayRecords = new ArrayList<>();
    private String formId;
    private SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 复用之前的 activity_record_list 布局即可
        setContentView(R.layout.activity_health_record_list);

        formId = getIntent().getStringExtra("FORM_ID");

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        getSupportActionBar().setTitle("健康日报历史表格");
        toolbar.setNavigationOnClickListener(v -> finish());

        recyclerView = findViewById(R.id.rv_records);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HealthRecordAdapter();
        recyclerView.setAdapter(adapter);

        TabLayout tabLayout = findViewById(R.id.tab_filter);
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) { filterRecords(tab.getPosition()); }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        loadData();
    }

    private void loadData() {
        Executors.newSingleThreadExecutor().execute(() -> {
            allRecords = AppDatabase.getInstance(this).diaryRecordDao().getRecordsByFormId(formId);
            Collections.sort(allRecords, (o1, o2) -> o2.dateString.compareTo(o1.dateString));
            runOnUiThread(() -> filterRecords(3));
        });
    }

    private void filterRecords(int tabPos) {
        Calendar cal = Calendar.getInstance();
        String filterDateStr = null;
        if (tabPos == 0) { cal.add(Calendar.DAY_OF_YEAR, -6); filterDateStr = sdf.format(cal.getTime()); }
        else if (tabPos == 1) { cal.add(Calendar.MONTH, -1); filterDateStr = sdf.format(cal.getTime()); }
        else if (tabPos == 2) { cal.add(Calendar.YEAR, -1); filterDateStr = sdf.format(cal.getTime()); }

        displayRecords.clear();
        for (DiaryRecord r : allRecords) {
            if (filterDateStr == null || r.dateString.compareTo(filterDateStr) >= 0) {
                displayRecords.add(r);
            }
        }
        adapter.notifyDataSetChanged();
    }

    class HealthRecordAdapter extends RecyclerView.Adapter<HealthRecordAdapter.ViewHolder> {
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_health_record_row, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            DiaryRecord r = displayRecords.get(position);

            // 日期截断：将 "2023-10-25" 截短为 "10-25"，节省表格横向空间
            String shortDate = r.dateString;
            if (shortDate.length() >= 10) {
                shortDate = shortDate.substring(5);
            }
            holder.tvDate.setText(shortDate);

            try {
                Map<String, Object> map = new Gson().fromJson(r.contentJson, new TypeToken<Map<String, Object>>(){}.getType());
                Map<String, Object> data = (Map<String, Object>) map.get("data");

                // 读取打分指标 (保持不变)
                setScoreText(holder.tvItch, data.get("itching_level"));
                setScoreText(holder.tvSleep, data.get("sleep_quality"));
                setScoreText(holder.tvExercise, data.get("exercise_rating"));
                setScoreText(holder.tvMood, data.get("mood_score"));

                // 读取所有文本字段 (如果没有填写，显示"-")
                String diet = getValidString(data, "diet_content");
                String med = getValidString(data, "medication_content");
                String exDetail = getValidString(data, "exercise_content");
                String note = getValidString(data, "daily_note");

                // 将换行符替换为空格，以保证在表格中显示整洁
                holder.tvDiet.setText(diet.replace("\n", " "));
                holder.tvMed.setText(med.replace("\n", " "));
                holder.tvExDetail.setText(exDetail.replace("\n", " "));
                holder.tvNote.setText(note.replace("\n", " "));

                // 确保全字段在表格里常驻显示，不需要像之前卡片那样隐藏
                holder.tvMed.setVisibility(View.VISIBLE);
                holder.tvExDetail.setVisibility(View.VISIBLE);
                holder.tvNote.setVisibility(View.VISIBLE);

            } catch (Exception ignored) {}
        }

        private String getValidString(Map<String, Object> data, String key) {
            if (data.containsKey(key) && data.get(key) != null) {
                String val = data.get(key).toString().trim();
                return val.isEmpty() ? "-" : val;
            }
            return "-";
        }

        private void setScoreText(TextView tv, Object val) {
            if (val == null) { tv.setText("-"); tv.setBackgroundColor(Color.TRANSPARENT); return; }
            int score = Double.valueOf(val.toString()).intValue();
            tv.setText(String.valueOf(score));

            // 1最差(深红)，5最好(深绿)
            int color;
            switch (score) {
                case 1: color = Color.parseColor("#FFCDD2"); break;
                case 2: color = Color.parseColor("#FFECB3"); break;
                case 3: color = Color.parseColor("#FFF9C4"); break;
                case 4: color = Color.parseColor("#DCEDC8"); break;
                case 5: color = Color.parseColor("#C8E6C9"); break;
                default: color = Color.TRANSPARENT;
            }
            // 使用圆角背景填充颜色
            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setColor(color);
            gd.setCornerRadius(8f);
            tv.setBackground(gd);
        }

        @Override public int getItemCount() { return displayRecords.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvDate, tvItch, tvSleep, tvExercise, tvMood, tvDiet, tvMed, tvExDetail, tvNote;
            ViewHolder(View v) {
                super(v);
                tvDate = v.findViewById(R.id.tv_row_date);
                tvItch = v.findViewById(R.id.tv_row_itch);
                tvSleep = v.findViewById(R.id.tv_row_sleep);
                tvExercise = v.findViewById(R.id.tv_row_exercise);
                tvMood = v.findViewById(R.id.tv_row_mood);

                tvDiet = v.findViewById(R.id.tv_row_diet);
                tvMed = v.findViewById(R.id.tv_row_med);      // 新增绑定
                tvExDetail = v.findViewById(R.id.tv_row_ex_detail); // 新增绑定
                tvNote = v.findViewById(R.id.tv_row_note);
            }
        }
    }}