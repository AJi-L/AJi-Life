package com.aji.life.ui.adct;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.aji.life.R;
import com.aji.life.db.AppDatabase;
import com.aji.life.db.DiaryRecord;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.highlight.Highlight;
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet;
import com.github.mikephil.charting.listener.OnChartValueSelectedListener;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.tabs.TabLayout;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

public class AdctHistoryActivity extends AppCompatActivity {

    private LineChart lineChart;
    private TabLayout tabTimeRange;
    private TextView tvDetailWeek, tvScoreDetails, tvConclusion;
    private RecyclerView rvWeekSelector;
    private WeekAdapter weekAdapter;
    private LinearLayoutManager weekLayoutManager;
    private ChipGroup chipGroup;

    private List<DiaryRecord> allRecords = new ArrayList<>();
    private static Map<Integer, DiaryRecord> weeklyRecords = new HashMap<>();
    private List<Integer> weekNumbers = new ArrayList<>();
    private int selectedWeek = -1;
    private SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private String formId = "aji_weekly_adct";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_adct_history);

        initViews();
        setupChart();
        setupWeekSelector();
        loadData();
    }

    private void initViews() {
        lineChart = findViewById(R.id.adct_history_line_chart);
        tabTimeRange = findViewById(R.id.tab_time_range);
        tvDetailWeek = findViewById(R.id.tv_adct_detail_week);
        tvScoreDetails = findViewById(R.id.tv_adct_score_details);
        tvConclusion = findViewById(R.id.tv_adct_conclusion);
        rvWeekSelector = findViewById(R.id.rv_horizontal_week_selector);
        ImageButton btnGlobalWeekPicker = findViewById(R.id.btn_global_week_picker);
        chipGroup = findViewById(R.id.chip_group_adct_indicators);

        Calendar cal = Calendar.getInstance();
        selectedWeek = cal.get(Calendar.WEEK_OF_YEAR);

        btnGlobalWeekPicker.setOnClickListener(v -> {
            // A week picker dialog can be implemented here.
            // For now, clicking re-centers to the current week.
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                c.set(year, month, dayOfMonth);
                int week = c.get(Calendar.WEEK_OF_YEAR);
                updateSelectedWeek(week);
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });

        tabTimeRange.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) { updateChart(); }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        findViewById(R.id.btn_goto_adct_record_list).setOnClickListener(v -> {
            Intent intent = new Intent(this, AdctRecordListActivity.class);
            startActivity(intent);
        });

        for (int i = 0; i < chipGroup.getChildCount(); i++) {
            ((Chip) chipGroup.getChildAt(i)).setOnCheckedChangeListener((buttonView, isChecked) -> updateChart());
        }
    }

    private void setupChart() {
        lineChart.getDescription().setEnabled(false);
        XAxis xAxis = lineChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGranularity(1f);

        YAxis leftAxis = lineChart.getAxisLeft();
        leftAxis.setAxisMinimum(0f);
        // YAxis max is set dynamically in updateChart
        lineChart.getAxisRight().setEnabled(false);

        lineChart.setOnChartValueSelectedListener(new OnChartValueSelectedListener() {
            @Override
            public void onValueSelected(Entry e, Highlight h) {
                if (e.getData() instanceof Integer) {
                    updateSelectedWeek((Integer) e.getData());
                }
            }
            @Override public void onNothingSelected() {}
        });
    }

    private void setupWeekSelector() {
        weekLayoutManager = new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false);
        rvWeekSelector.setLayoutManager(weekLayoutManager);
        new LinearSnapHelper().attachToRecyclerView(rvWeekSelector);
        weekAdapter = new WeekAdapter(week -> updateSelectedWeek(week));
        rvWeekSelector.setAdapter(weekAdapter);
    }

    private void loadData() {
        Executors.newSingleThreadExecutor().execute(() -> {
            allRecords = AppDatabase.getInstance(this).diaryRecordDao().getRecordsByFormId(formId);
            Collections.sort(allRecords, (o1, o2) -> o1.dateString.compareTo(o2.dateString));

            weeklyRecords.clear();
            weekNumbers.clear();
            Calendar cal = Calendar.getInstance();
            for (DiaryRecord record : allRecords) {
                try {
                    Date date = sdf.parse(record.dateString);
                    cal.setTime(date);
                    int weekOfYear = cal.get(Calendar.WEEK_OF_YEAR);
                    if (!weeklyRecords.containsKey(weekOfYear)) {
                        weeklyRecords.put(weekOfYear, record);
                        weekNumbers.add(weekOfYear);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            runOnUiThread(() -> {
                weekAdapter.setWeeks(weekNumbers);
                updateChart();
                updateSelectedWeek(selectedWeek);
                scrollToWeek(selectedWeek);
            });
        });
    }

    private void updateChart() {
        if (weeklyRecords.isEmpty()) return;

        List<ILineDataSet> dataSets = new ArrayList<>();
        final List<Integer> chartWeeks = new ArrayList<>();

        // Prepare lists for each score type
        List<Entry> totalScores = new ArrayList<>();
        List<Entry> adct1_scores = new ArrayList<>();
        List<Entry> adct2_scores = new ArrayList<>();
        List<Entry> adct3_scores = new ArrayList<>();
        List<Entry> adct4_scores = new ArrayList<>();
        List<Entry> adct5_scores = new ArrayList<>();
        List<Entry> adct6_scores = new ArrayList<>();

        int displayIdx = 0;
        for (Integer week : weekNumbers) {
            DiaryRecord r = weeklyRecords.get(week);
            if (r != null) {
                chartWeeks.add(week);
                try {
                    Map<String, Object> map = new Gson().fromJson(r.contentJson, new TypeToken<Map<String, Object>>(){}.getType());
                    Map<String, Object> data = (Map<String, Object>) map.get("data");

                    float s1 = data.containsKey("adct_1_severity") ? Float.parseFloat(data.get("adct_1_severity").toString()) : 0;
                    float s2 = data.containsKey("adct_2_itch_days") ? Float.parseFloat(data.get("adct_2_itch_days").toString()) : 0;
                    float s3 = data.containsKey("adct_3_bothered") ? Float.parseFloat(data.get("adct_3_bothered").toString()) : 0;
                    float s4 = data.containsKey("adct_4_sleep") ? Float.parseFloat(data.get("adct_4_sleep").toString()) : 0;
                    float s5 = data.containsKey("adct_5_impact") ? Float.parseFloat(data.get("adct_5_impact").toString()) : 0;
                    float s6 = data.containsKey("adct_6_mood") ? Float.parseFloat(data.get("adct_6_mood").toString()) : 0;
                    float total = s1 + s2 + s3 + s4 + s5 + s6;

                    totalScores.add(new Entry((float) displayIdx, total, week));
                    adct1_scores.add(new Entry((float) displayIdx, s1, week));
                    adct2_scores.add(new Entry((float) displayIdx, s2, week));
                    adct3_scores.add(new Entry((float) displayIdx, s3, week));
                    adct4_scores.add(new Entry((float) displayIdx, s4, week));
                    adct5_scores.add(new Entry((float) displayIdx, s5, week));
                    adct6_scores.add(new Entry((float) displayIdx, s6, week));

                } catch (Exception ignored) {}
                displayIdx++;
            }
        }

        // Add datasets based on chip selection
        if (((Chip)findViewById(R.id.chip_total_score)).isChecked()) dataSets.add(createDataSet(totalScores, "Total", Color.parseColor("#2196F3")));
        if (((Chip)findViewById(R.id.chip_adct_1)).isChecked()) dataSets.add(createDataSet(adct1_scores, "Severity", Color.parseColor("#9C27B0")));
        if (((Chip)findViewById(R.id.chip_adct_2)).isChecked()) dataSets.add(createDataSet(adct2_scores, "Itch", Color.parseColor("#4CAF50")));
        if (((Chip)findViewById(R.id.chip_adct_3)).isChecked()) dataSets.add(createDataSet(adct3_scores, "Bothered", Color.parseColor("#FF9800")));
        if (((Chip)findViewById(R.id.chip_adct_4)).isChecked()) dataSets.add(createDataSet(adct4_scores, "Sleep", Color.parseColor("#00BCD4")));
        if (((Chip)findViewById(R.id.chip_adct_5)).isChecked()) dataSets.add(createDataSet(adct5_scores, "Impact", Color.parseColor("#F44336")));
        if (((Chip)findViewById(R.id.chip_adct_6)).isChecked()) dataSets.add(createDataSet(adct6_scores, "Mood", Color.parseColor("#8BC34A")));

        // Set Y-axis max based on visible data
        float maxScore = ((Chip)findViewById(R.id.chip_total_score)).isChecked() ? 24f : 4f;
        lineChart.getAxisLeft().setAxisMaximum(maxScore);


        XAxis xAxis = lineChart.getXAxis();
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int idx = Math.round(value);
                if (idx >= 0 && idx < chartWeeks.size()) {
                    return "W" + chartWeeks.get(idx);
                }
                return "";
            }
        });

        lineChart.setData(new LineData(dataSets));
        lineChart.invalidate();
    }

    private LineDataSet createDataSet(List<Entry> entries, String label, int color) {
        LineDataSet ds = new LineDataSet(entries, label);
        ds.setColor(color);
        ds.setCircleColor(color);
        ds.setLineWidth(2f);
        ds.setValueTextSize(9f);
        return ds;
    }


    private void updateSelectedWeek(int week) {
        this.selectedWeek = week;
        weekAdapter.setSelectedWeek(week);
        scrollToWeek(week);

        DiaryRecord r = weeklyRecords.get(week);
        if (r != null) {
            try {
                Date date = sdf.parse(r.dateString);
                Calendar cal = Calendar.getInstance();
                cal.setTime(date);
                int year = cal.get(Calendar.YEAR);
                cal.set(Calendar.DAY_OF_WEEK, cal.getFirstDayOfWeek());
                String startDate = new SimpleDateFormat("MM.dd", Locale.getDefault()).format(cal.getTime());
                cal.add(Calendar.DAY_OF_WEEK, 6);
                String endDate = new SimpleDateFormat("MM.dd", Locale.getDefault()).format(cal.getTime());

                tvDetailWeek.setText(String.format(Locale.getDefault(), "%d年 第%d周 (%s - %s)", year, week, startDate, endDate));

                Map<String, Object> map = new Gson().fromJson(r.contentJson, new TypeToken<Map<String, Object>>(){}.getType());
                Map<String, Object> data = (Map<String, Object>) map.get("data");

                float s1 = data.containsKey("adct_1_severity") ? Float.parseFloat(data.get("adct_1_severity").toString()) : 0;
                float s2 = data.containsKey("adct_2_itch_days") ? Float.parseFloat(data.get("adct_2_itch_days").toString()) : 0;
                float s3 = data.containsKey("adct_3_bothered") ? Float.parseFloat(data.get("adct_3_bothered").toString()) : 0;
                float s4 = data.containsKey("adct_4_sleep") ? Float.parseFloat(data.get("adct_4_sleep").toString()) : 0;
                float s5 = data.containsKey("adct_5_impact") ? Float.parseFloat(data.get("adct_5_impact").toString()) : 0;
                float s6 = data.containsKey("adct_6_mood") ? Float.parseFloat(data.get("adct_6_mood").toString()) : 0;
                float total = s1 + s2 + s3 + s4 + s5 + s6;

                String detail = String.format(Locale.getDefault(),
                        "ADCT 评估总分: %.0f / 24 分\n\n" +
                                "严重度: %.0f, 瘙痒: %.0f, 困扰: %.0f, 睡眠: %.0f, 日常: %.0f, 情绪: %.0f",
                        total, s1, s2, s3, s4, s5, s6);

                tvScoreDetails.setText(detail);
                if (total >= 7) {
                    tvConclusion.setText("提示：ADCT 总分 ≥ 7 分，提示您的特应性皮炎当前可能未得到良好控制。");
                    tvConclusion.setTextColor(Color.RED);
                } else {
                    tvConclusion.setText("提示：ADCT 总分 < 7 分，目前控制情况较好。");
                    tvConclusion.setTextColor(Color.parseColor("#4CAF50"));
                }
            } catch (Exception ignored) {}
        } else {
            tvDetailWeek.setText(String.format(Locale.getDefault(), "第%d周", week));
            tvScoreDetails.setText("暂无记录");
            tvConclusion.setText("");
        }
    }

    private void scrollToWeek(int week) {
        rvWeekSelector.post(() -> {
            int pos = weekAdapter.getPositionForWeek(week);
            if (pos != -1) {
                weekLayoutManager.scrollToPositionWithOffset(pos, rvWeekSelector.getWidth() / 2 - 80);
            }
        });
    }

    // --- WeekAdapter ---
    private static class WeekAdapter extends RecyclerView.Adapter<WeekAdapter.WeekViewHolder> {
        private final List<Integer> weeks = new ArrayList<>();
        private int selectedWeek;
        private final OnWeekClickListener listener;

        public interface OnWeekClickListener {
            void onWeekClick(int week);
        }

        WeekAdapter(OnWeekClickListener listener) {
            this.listener = listener;
        }

        public void setWeeks(List<Integer> weeks) {
            this.weeks.clear();
            this.weeks.addAll(weeks);
            notifyDataSetChanged();
        }

        public void setSelectedWeek(int week) {
            this.selectedWeek = week;
            notifyDataSetChanged();
        }



        public int getPositionForWeek(int week) {
            return weeks.indexOf(week);
        }

        @NonNull
        @Override
        public WeekViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_calendar_week, parent, false);
            return new WeekViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull WeekViewHolder holder, int position) {
            int week = weeks.get(position);
            holder.tvWeekNumber.setText("W" + week);
            DiaryRecord r = weeklyRecords.get(week);
            if (r != null && r.dateString.length() >= 4) {
                holder.tvWeekYear.setText(r.dateString.substring(0, 4));
            } else {
                holder.tvWeekYear.setText("");
            }
            if (week == selectedWeek) {
                holder.itemView.setBackgroundColor(Color.parseColor("#E3F2FD"));
            } else {
                holder.itemView.setBackgroundColor(Color.TRANSPARENT);
            }

            holder.itemView.setOnClickListener(v -> listener.onWeekClick(week));
        }



        @Override
        public int getItemCount() {
            return weeks.size();
        }

        static class WeekViewHolder extends RecyclerView.ViewHolder {
            TextView tvWeekNumber, tvWeekRange, tvWeekYear; // 新增 tvWeekYear
            WeekViewHolder(@NonNull View itemView) {
                super(itemView);
                tvWeekNumber = itemView.findViewById(R.id.tv_week_number);
                tvWeekRange = itemView.findViewById(R.id.tv_week_range);
                tvWeekYear = itemView.findViewById(R.id.tv_week_year); // 绑定 ID
            }
        }
    }
}