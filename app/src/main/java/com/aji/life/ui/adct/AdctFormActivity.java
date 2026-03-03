package com.aji.life.ui.adct;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.aji.life.R;
import com.aji.life.db.AppDatabase;
import com.aji.life.db.DiaryRecord;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

public class AdctFormActivity extends AppCompatActivity {

    private TextView tvDate;
    private RadioGroup[] rgs = new RadioGroup[6];
    private Button btnSave;

    private String startDate, endDate;
    private DiaryRecord existingRecord = null;
    private final String FORM_ID = "aji_weekly_adct";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_adct_form);

        tvDate = findViewById(R.id.tv_adct_date);
        btnSave = findViewById(R.id.btn_save_adct);

        rgs[0] = findViewById(R.id.rg_q1);
        rgs[1] = findViewById(R.id.rg_q2);
        rgs[2] = findViewById(R.id.rg_q3);
        rgs[3] = findViewById(R.id.rg_q4);
        rgs[4] = findViewById(R.id.rg_q5);
        rgs[5] = findViewById(R.id.rg_q6);

        // 初始化当前日期并计算所在周
        updateWeekRange(Calendar.getInstance());

        tvDate.setOnClickListener(v -> showDatePicker());
        btnSave.setOnClickListener(v -> saveRecord());
    }

    private void showDatePicker() {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            cal.set(year, month, dayOfMonth);
            updateWeekRange(cal);
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateWeekRange(Calendar cal) {
        cal.setFirstDayOfWeek(Calendar.MONDAY);
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        startDate = sdf.format(cal.getTime());

        cal.add(Calendar.DAY_OF_WEEK, 6);
        endDate = sdf.format(cal.getTime());

        tvDate.setText(startDate + " ~ " + endDate + " (点击修改周)");

        loadWeekData();
    }

    private void loadWeekData() {
        // 先清空所有选中状态
        for (RadioGroup rg : rgs) {
            if (rg != null) rg.clearCheck();
        }

        Executors.newSingleThreadExecutor().execute(() -> {
            existingRecord = AppDatabase.getInstance(this).diaryRecordDao().getRecordByDateRange(FORM_ID, startDate, endDate);
            runOnUiThread(() -> {
                if (existingRecord != null) {
                    btnSave.setText("更新本周 ADCT 数据");
                    try {
                        Map<String, Object> map = new Gson().fromJson(existingRecord.contentJson, new TypeToken<Map<String, Object>>(){}.getType());
                        Map<String, Object> data = (Map<String, Object>) map.get("data");

                        if(data.containsKey("adct_1_severity") && rgs[0] != null) rgs[0].check(rgs[0].getChildAt(Double.valueOf(data.get("adct_1_severity").toString()).intValue()).getId());
                        if(data.containsKey("adct_2_itch_days") && rgs[1] != null) rgs[1].check(rgs[1].getChildAt(Double.valueOf(data.get("adct_2_itch_days").toString()).intValue()).getId());
                        if(data.containsKey("adct_3_bothered") && rgs[2] != null) rgs[2].check(rgs[2].getChildAt(Double.valueOf(data.get("adct_3_bothered").toString()).intValue()).getId());
                        if(data.containsKey("adct_4_sleep") && rgs[3] != null) rgs[3].check(rgs[3].getChildAt(Double.valueOf(data.get("adct_4_sleep").toString()).intValue()).getId());
                        if(data.containsKey("adct_5_impact") && rgs[4] != null) rgs[4].check(rgs[4].getChildAt(Double.valueOf(data.get("adct_5_impact").toString()).intValue()).getId());
                        if(data.containsKey("adct_6_mood") && rgs[5] != null) rgs[5].check(rgs[5].getChildAt(Double.valueOf(data.get("adct_6_mood").toString()).intValue()).getId());
                    } catch (Exception ignored) {}
                } else {
                    btnSave.setText("提交 ADCT 评估");
                }
            });
        });
    }

    private void saveRecord() {
        for (int i = 0; i < rgs.length; i++) {
            if (rgs[i] != null && rgs[i].getCheckedRadioButtonId() == -1) {
                Toast.makeText(this, "第 " + (i + 1) + " 题还没做哦", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        btnSave.setEnabled(false);
        Executors.newSingleThreadExecutor().execute(() -> {
            Map<String, Object> dataMap = new HashMap<>();

            if (rgs[0] != null) dataMap.put("adct_1_severity", rgs[0].indexOfChild(findViewById(rgs[0].getCheckedRadioButtonId())));
            if (rgs[1] != null) dataMap.put("adct_2_itch_days", rgs[1].indexOfChild(findViewById(rgs[1].getCheckedRadioButtonId())));
            if (rgs[2] != null) dataMap.put("adct_3_bothered", rgs[2].indexOfChild(findViewById(rgs[2].getCheckedRadioButtonId())));
            if (rgs[3] != null) dataMap.put("adct_4_sleep", rgs[3].indexOfChild(findViewById(rgs[3].getCheckedRadioButtonId())));
            if (rgs[4] != null) dataMap.put("adct_5_impact", rgs[4].indexOfChild(findViewById(rgs[4].getCheckedRadioButtonId())));
            if (rgs[5] != null) dataMap.put("adct_6_mood", rgs[5].indexOfChild(findViewById(rgs[5].getCheckedRadioButtonId())));

            String recordJson = com.aji.life.utils.StorageManager.saveRecordToFile(this, FORM_ID, endDate, dataMap);

            if (recordJson != null) {
                DiaryRecord record = existingRecord != null ? existingRecord : new DiaryRecord();
                Map<String, Object> finalEntry = new HashMap<>();
                finalEntry.put("id", String.valueOf(System.currentTimeMillis()));
                finalEntry.put("timestamp", System.currentTimeMillis());
                finalEntry.put("date", endDate); // ADCT 数据按周末这一天作为唯一记录归档
                finalEntry.put("data", dataMap);

                record.formId = FORM_ID;
                record.timestamp = System.currentTimeMillis();
                record.dateString = endDate;
                record.contentJson = new Gson().toJson(finalEntry);

                if (existingRecord != null) AppDatabase.getInstance(this).diaryRecordDao().update(record);
                else AppDatabase.getInstance(this).diaryRecordDao().insert(record);

                runOnUiThread(() -> { Toast.makeText(this, "ADCT 评估提交成功！", Toast.LENGTH_SHORT).show(); finish(); });

                // 【新增】：自动 Push
                if (com.aji.life.utils.SharedPrefsHelper.isAutoPushEnabled(this)) {
                    com.aji.life.utils.GitSyncManager.performSync(getApplicationContext(), new com.aji.life.utils.GitSyncManager.SyncCallback() {
                        @Override public void onSuccess(String msg) {}
                        @Override public void onError(String err) {}
                    });
                }
            }
        });
    }
}