package com.aji.life.ui.health;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.aji.life.R;
import com.aji.life.db.AppDatabase;
import com.aji.life.db.DiaryRecord;
import com.aji.life.ui.CalendarAdapter;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.highlight.Highlight;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

public class HealthHistoryActivity extends AppCompatActivity {

    private LineChart lineChart;
    private TabLayout tabTimeRange;
    private ChipGroup chipIndicators;
    private TextView tvDetailDate, tvDetailDiet, tvDetailNote;
    private RecyclerView rvCalendar;
    private ImageButton btnGlobalCalendar;
    private CalendarAdapter calendarAdapter;
    private LinearLayoutManager calendarLayoutManager;

    private List<DiaryRecord> allRecords = new ArrayList<>();
    private String selectedDate = "";
    private SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private String formId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_health_history);

        formId = getIntent().getStringExtra("FORM_ID");

        initViews();
        setupChart();
        setupCalendar();
        loadData();
    }

    private void initViews() {
        lineChart = findViewById(R.id.history_line_chart);
        tabTimeRange = findViewById(R.id.tab_time_range);
        chipIndicators = findViewById(R.id.chip_group_indicators);
        tvDetailDate = findViewById(R.id.tv_history_detail_date);
        tvDetailDiet = findViewById(R.id.tv_history_diet);
        tvDetailNote = findViewById(R.id.tv_history_note);
        rvCalendar = findViewById(R.id.rv_horizontal_calendar);
        btnGlobalCalendar = findViewById(R.id.btn_global_calendar);

        selectedDate = sdf.format(new Date());

        btnGlobalCalendar.setOnLongClickListener(v -> {
            updateSelectedDate(sdf.format(new Date()));
            return true;
        });

        btnGlobalCalendar.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            try {
                Date d = sdf.parse(selectedDate);
                if (d != null) c.setTime(d);
            } catch (Exception ignored) {}

            new DatePickerDialog(this, (view1, year, month, dayOfMonth) -> {
                String date = String.format(Locale.getDefault(), "%d-%02d-%02d", year, month + 1, dayOfMonth);
                updateSelectedDate(date);
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });

        tabTimeRange.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) { updateChart(); }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        for (int i = 0; i < chipIndicators.getChildCount(); i++) {
            Chip chip = (Chip) chipIndicators.getChildAt(i);
            chip.setChecked(true); 
            chip.setOnCheckedChangeListener((buttonView, isChecked) -> updateChart());
        }

        findViewById(R.id.btn_goto_record_list).setOnClickListener(v -> {
            Intent intent = new Intent(this, HealthRecordListActivity.class); // <--- 改为专属的健康表格类
            intent.putExtra("FORM_ID", formId);
            startActivity(intent);
        });
    }

    private void setupChart() {
        lineChart.getDescription().setEnabled(false);
        lineChart.setDrawGridBackground(false);
        
        XAxis xAxis = lineChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setGranularity(1f);
        xAxis.setGranularityEnabled(true);

        YAxis leftAxis = lineChart.getAxisLeft();
        leftAxis.setGranularity(1f);
        leftAxis.setAxisMinimum(0.5f);
        leftAxis.setAxisMaximum(5.5f);
        leftAxis.setDrawGridLines(true);
        lineChart.getAxisRight().setEnabled(false);
        
        lineChart.setOnChartValueSelectedListener(new OnChartValueSelectedListener() {
            @Override
            public void onValueSelected(Entry e, Highlight h) {
                if (e.getData() instanceof String) {
                    updateSelectedDate((String) e.getData());
                }
            }
            @Override public void onNothingSelected() {}
        });
    }

    private void setupCalendar() {
        calendarLayoutManager = new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false);
        rvCalendar.setLayoutManager(calendarLayoutManager);
        new LinearSnapHelper().attachToRecyclerView(rvCalendar);
        
        calendarAdapter = new CalendarAdapter(date -> updateSelectedDate(date));
        rvCalendar.setAdapter(calendarAdapter);
    }

    private void loadData() {
        Executors.newSingleThreadExecutor().execute(() -> {
            allRecords = AppDatabase.getInstance(this).diaryRecordDao().getRecordsByFormId(formId);
            Collections.sort(allRecords, (o1, o2) -> o1.dateString.compareTo(o2.dateString));
            runOnUiThread(() -> {
                updateChart();
                updateDetailCard(selectedDate);
                scrollToDate(selectedDate);
            });
        });
    }

    private void updateChart() {
        if (allRecords == null || allRecords.isEmpty()) return;

        int tabPos = tabTimeRange.getSelectedTabPosition();
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        
        String filterDateStr = null;
        if (tabPos == 0) {
            cal.add(Calendar.DAY_OF_YEAR, -6);
            filterDateStr = sdf.format(cal.getTime());
        } else if (tabPos == 1) {
            cal.add(Calendar.MONTH, -1);
            filterDateStr = sdf.format(cal.getTime());
        } else if (tabPos == 2) {
            cal.add(Calendar.YEAR, -1);
            filterDateStr = sdf.format(cal.getTime());
        }

        List<Entry> itchEntries = new ArrayList<>();
        List<Entry> sleepEntries = new ArrayList<>();
        List<Entry> exerciseEntries = new ArrayList<>();
        List<Entry> moodEntries = new ArrayList<>();
        final List<String> filteredDates = new ArrayList<>();

        Gson gson = new Gson();
        int displayIdx = 0;
        for (DiaryRecord r : allRecords) {
            if (filterDateStr != null && r.dateString.compareTo(filterDateStr) < 0) continue;

            filteredDates.add(r.dateString);
            try {
                Map<String, Object> map = gson.fromJson(r.contentJson, new TypeToken<Map<String, Object>>(){}.getType());
                Map<String, Object> data = (Map<String, Object>) map.get("data");
                
                float x = (float) displayIdx++; 
                if (data.containsKey("itching_level")) itchEntries.add(new Entry(x, Float.parseFloat(data.get("itching_level").toString()), r.dateString));
                if (data.containsKey("sleep_quality")) sleepEntries.add(new Entry(x, Float.parseFloat(data.get("sleep_quality").toString()), r.dateString));
                if (data.containsKey("exercise_intensity")) exerciseEntries.add(new Entry(x, Float.parseFloat(data.get("exercise_intensity").toString()), r.dateString));
                if (data.containsKey("exercise_rating")) exerciseEntries.add(new Entry(x, Float.parseFloat(data.get("exercise_rating").toString()), r.dateString));
                if (data.containsKey("mood_score")) moodEntries.add(new Entry(x, Float.parseFloat(data.get("mood_score").toString()), r.dateString));
            } catch (Exception ignored) {}
        }

        XAxis xAxis = lineChart.getXAxis();
        xAxis.setAxisMinimum(-0.3f);
        xAxis.setAxisMaximum(filteredDates.size() - 0.7f > -0.3f ? filteredDates.size() - 0.7f : 0.3f);
        
        int labelCount = Math.min(filteredDates.size(), 10);
        xAxis.setLabelCount(labelCount, false);

        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int idx = Math.round(value);
                if (idx >= 0 && idx < filteredDates.size()) {
                    String d = filteredDates.get(idx);
                    return d.substring(5).replace("-", ""); 
                }
                return "";
            }
        });

        LineData lineData = new LineData();
        if (((Chip)findViewById(R.id.chip_itch)).isChecked()) lineData.addDataSet(createDataSet(itchEntries, "瘙痒", Color.parseColor("#2196F3")));
        if (((Chip)findViewById(R.id.chip_sleep)).isChecked()) lineData.addDataSet(createDataSet(sleepEntries, "睡眠", Color.parseColor("#9C27B0")));
        if (((Chip)findViewById(R.id.chip_exercise)).isChecked()) lineData.addDataSet(createDataSet(exerciseEntries, "运动", Color.parseColor("#4CAF50")));
        if (((Chip)findViewById(R.id.chip_mood)).isChecked()) lineData.addDataSet(createDataSet(moodEntries, "心情", Color.parseColor("#FF9800")));

        lineChart.setData(lineData);
        lineChart.notifyDataSetChanged();
        lineChart.invalidate();
    }

    private LineDataSet createDataSet(List<Entry> entries, String label, int color) {
        LineDataSet ds = new LineDataSet(entries, label);
        ds.setColor(color);
        ds.setCircleColor(color);
        ds.setLineWidth(2.5f);
        ds.setCircleRadius(4f);
        ds.setDrawValues(false);
        ds.setMode(LineDataSet.Mode.CUBIC_BEZIER);
        return ds;
    }

    private void updateSelectedDate(String date) {
        if (this.selectedDate.equals(date)) return;
        this.selectedDate = date;
        updateDetailCard(date);
        calendarAdapter.setSelectedDate(date);
        scrollToDate(date);
    }

    private void scrollToDate(String date) {
        rvCalendar.post(() -> {
            int pos = calendarAdapter.getPositionForDate(date);
            if (pos != -1) {
                calendarLayoutManager.scrollToPositionWithOffset(pos, rvCalendar.getWidth() / 2 - 80);
            }
        });
    }

    private void updateDetailCard(String date) {
        tvDetailDate.setText(date);
        tvDetailDiet.setText("暂无记录");
        tvDetailNote.setText("暂无备注");

        for (DiaryRecord r : allRecords) {
            if (r.dateString.equals(date)) {
                try {
                    Map<String, Object> map = new Gson().fromJson(r.contentJson, new TypeToken<Map<String, Object>>(){}.getType());
                    Map<String, Object> data = (Map<String, Object>) map.get("data");

                    String diet = data.containsKey("diet_content") ? String.valueOf(data.get("diet_content")) : "暂无记录";
                    // 兼容旧版
                    if (diet.equals("暂无记录") && data.containsKey("diet_breakfast")) {
                        diet = "早: " + data.get("diet_breakfast") + "\n午: " + data.get("diet_lunch") + "\n晚: " + data.get("diet_dinner");
                    }

                    String medication = data.containsKey("medication_content") ? String.valueOf(data.get("medication_content")) : "暂无记录";
                    String exercise = data.containsKey("exercise_content") ? String.valueOf(data.get("exercise_content")) : "暂无记录";
                    String note = data.containsKey("daily_note") ? String.valueOf(data.get("daily_note")) : "无";

                    String detail = "🍎 【饮食】\n" + diet + "\n\n" +
                            "💊 【用药】\n" + medication + "\n\n" +
                            "🏃 【运动】\n" + exercise;

                    tvDetailDiet.setText(detail);
                    tvDetailNote.setText(note);
                } catch (Exception ignored) {}
                break;
            }
        }
    }
}