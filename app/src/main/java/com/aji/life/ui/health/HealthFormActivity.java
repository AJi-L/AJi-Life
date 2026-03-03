package com.aji.life.ui.health;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.SeekBar;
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
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

public class HealthFormActivity extends AppCompatActivity {

    private TextView tvDate, tvItchVal, tvSleepVal, tvMoodVal, tvExerciseRatingVal;
    private SeekBar sbItch, sbSleep, sbMood, sbExerciseRating;
    private EditText etDiet, etMedication, etExercise, etNote;
    private Button btnSave;

    private String currentDateStr;
    private DiaryRecord existingRecord = null;
    private final String FORM_ID = "aji_daily_log";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_health_form);

        initViews();
        setupListeners();
        loadTodayData();
    }

    private void initViews() {
        tvDate = findViewById(R.id.tv_date_picker);
        tvItchVal = findViewById(R.id.tv_itching_val);
        tvSleepVal = findViewById(R.id.tv_sleep_val);
        tvMoodVal = findViewById(R.id.tv_mood_val);
        tvExerciseRatingVal = findViewById(R.id.tv_exercise_rating_val);

        sbItch = findViewById(R.id.sb_itching);
        sbSleep = findViewById(R.id.sb_sleep);
        sbMood = findViewById(R.id.sb_mood);
        sbExerciseRating = findViewById(R.id.sb_exercise_rating);

        etDiet = findViewById(R.id.et_diet);
        etMedication = findViewById(R.id.et_medication);
        etExercise = findViewById(R.id.et_exercise);
        etNote = findViewById(R.id.et_note);
        btnSave = findViewById(R.id.btn_save);

        currentDateStr = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        tvDate.setText(currentDateStr);
    }

    private void setupListeners() {
        tvDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            try { cal.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(currentDateStr)); } catch (Exception ignored) {}
            new DatePickerDialog(this, (view, y, m, d) -> {
                currentDateStr = String.format(Locale.getDefault(), "%d-%02d-%02d", y, m + 1, d);
                tvDate.setText(currentDateStr);
                loadTodayData();
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        // UI偏移量+1，因为进度条是0-4，我们想让用户看到1-5
        sbItch.setOnSeekBarChangeListener(new SimpleSeekBarListener(tvItchVal, 1));
        sbSleep.setOnSeekBarChangeListener(new SimpleSeekBarListener(tvSleepVal, 1));
        sbMood.setOnSeekBarChangeListener(new SimpleSeekBarListener(tvMoodVal, 1));
        sbExerciseRating.setOnSeekBarChangeListener(new SimpleSeekBarListener(tvExerciseRatingVal, 1));

        btnSave.setOnClickListener(v -> saveRecord());
    }

    private void loadTodayData() {
        Executors.newSingleThreadExecutor().execute(() -> {
            existingRecord = AppDatabase.getInstance(this).diaryRecordDao().getRecordByDate(FORM_ID, currentDateStr);
            runOnUiThread(() -> {
                if (existingRecord != null) {
                    btnSave.setText("更新健康记录");
                    try {
                        Map<String, Object> map = new Gson().fromJson(existingRecord.contentJson, new TypeToken<Map<String, Object>>(){}.getType());
                        if (map.containsKey("data")) {
                            Map<String, Object> data = (Map<String, Object>) map.get("data");

                            // 读取数据库的1-5分，恢复到进度条时需要-1
                            if(data.containsKey("itching_level")) sbItch.setProgress(Double.valueOf(data.get("itching_level").toString()).intValue() - 1);
                            if(data.containsKey("sleep_quality")) sbSleep.setProgress(Double.valueOf(data.get("sleep_quality").toString()).intValue() - 1);
                            if(data.containsKey("mood_score")) sbMood.setProgress(Double.valueOf(data.get("mood_score").toString()).intValue() - 1);
                            if(data.containsKey("exercise_rating")) sbExerciseRating.setProgress(Double.valueOf(data.get("exercise_rating").toString()).intValue() - 1);

                            etDiet.setText(data.containsKey("diet_content") ? data.get("diet_content").toString() : "");
                            etMedication.setText(data.containsKey("medication_content") ? data.get("medication_content").toString() : "");
                            etExercise.setText(data.containsKey("exercise_content") ? data.get("exercise_content").toString() : "");
                            etNote.setText(data.containsKey("daily_note") ? data.get("daily_note").toString() : "");
                        }
                    } catch (Exception ignored) {}
                } else {
                    btnSave.setText("保存今日健康记录");
                    // 默认都给中间分值 (progress=2 即 3分)
                    sbItch.setProgress(2); sbSleep.setProgress(2); sbMood.setProgress(2); sbExerciseRating.setProgress(0);
                    etDiet.setText(""); etMedication.setText(""); etExercise.setText(""); etNote.setText("");
                }
            });
        });
    }

    private void saveRecord() {
        btnSave.setEnabled(false);
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                Map<String, Object> dataMap = new HashMap<>();
                // 保存到数据库的值，真实范围为 1-5 (progress + 1)
                dataMap.put("itching_level", sbItch.getProgress() + 1);
                dataMap.put("sleep_quality", sbSleep.getProgress() + 1);
                dataMap.put("mood_score", sbMood.getProgress() + 1);
                dataMap.put("exercise_rating", sbExerciseRating.getProgress() + 1);

                dataMap.put("diet_content", etDiet.getText().toString().trim());
                dataMap.put("medication_content", etMedication.getText().toString().trim());
                dataMap.put("exercise_content", etExercise.getText().toString().trim());
                dataMap.put("daily_note", etNote.getText().toString().trim());

                Map<String, Object> finalEntry = new HashMap<>();
                finalEntry.put("id", String.valueOf(System.currentTimeMillis()));
                finalEntry.put("timestamp", System.currentTimeMillis());
                finalEntry.put("date", currentDateStr);
                finalEntry.put("data", dataMap);

                DiaryRecord record = existingRecord != null ? existingRecord : new DiaryRecord();
                record.formId = FORM_ID;
                record.timestamp = System.currentTimeMillis();
                record.dateString = currentDateStr;
                record.contentJson = new Gson().toJson(finalEntry);

                if (existingRecord != null) AppDatabase.getInstance(this).diaryRecordDao().update(record);
                else AppDatabase.getInstance(this).diaryRecordDao().insert(record);

                // 【修复】：先保存到 JSON 文件夹
                String recordJson = com.aji.life.utils.StorageManager.saveRecordToFile(this, FORM_ID, currentDateStr, dataMap);

                if (recordJson != null) {
                    DiaryRecord diaryRecord = existingRecord != null ? existingRecord : new DiaryRecord();
                    diaryRecord.formId = FORM_ID;
                    diaryRecord.timestamp = System.currentTimeMillis();
                    diaryRecord.dateString = currentDateStr;
                    diaryRecord.contentJson = recordJson;

                    if (existingRecord != null) AppDatabase.getInstance(this).diaryRecordDao().update(diaryRecord);
                    else AppDatabase.getInstance(this).diaryRecordDao().insert(diaryRecord);

                    runOnUiThread(() -> { Toast.makeText(this, "保存成功", Toast.LENGTH_SHORT).show(); finish(); });

                    // 【新增】：自动 Push
                    if (com.aji.life.utils.SharedPrefsHelper.isAutoPushEnabled(this)) {
                        com.aji.life.utils.GitSyncManager.performSync(getApplicationContext(), new com.aji.life.utils.GitSyncManager.SyncCallback() {
                            @Override public void onSuccess(String msg) {}
                            @Override public void onError(String err) {}
                        });
                    }
                }


                runOnUiThread(() -> {
                    Toast.makeText(this, "保存成功", Toast.LENGTH_SHORT).show();
                    finish();
                });
            } catch (Exception e) {
                runOnUiThread(() -> { btnSave.setEnabled(true); Toast.makeText(this, "保存失败", Toast.LENGTH_SHORT).show(); });
            }
        });
    }

    private class SimpleSeekBarListener implements SeekBar.OnSeekBarChangeListener {
        TextView tv; int offset;
        SimpleSeekBarListener(TextView tv, int offset) { this.tv = tv; this.offset = offset; }
        @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) { tv.setText(String.valueOf(progress + offset)); }
        @Override public void onStartTrackingTouch(SeekBar seekBar) {}
        @Override public void onStopTrackingTouch(SeekBar seekBar) {}
    }
}