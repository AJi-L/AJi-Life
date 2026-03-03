package com.aji.life.ui.success;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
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

public class SuccessDiaryFormActivity extends AppCompatActivity {

    private TextView tvDate;
    private EditText etContent;
    private Button btnSave;

    private String currentDateStr;
    private DiaryRecord existingRecord = null;
    private final String FORM_ID = "aji_success_diary";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_success_diary_form);

        tvDate = findViewById(R.id.tv_date_picker);
        etContent = findViewById(R.id.et_success_content);
        btnSave = findViewById(R.id.btn_save);

        // 1. 初始化日期
        currentDateStr = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        tvDate.setText(currentDateStr);
        tvDate.setOnClickListener(v -> showDatePicker());

        // 3. 加载今日数据（如果已有）
        loadTodayData();

        // 4. 保存数据
        btnSave.setOnClickListener(v -> saveRecord());
    }

    private void showDatePicker() {
        Calendar cal = Calendar.getInstance();
        try {
            cal.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(currentDateStr));
        } catch (Exception ignored) {}

        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            currentDateStr = String.format(Locale.getDefault(), "%d-%02d-%02d", year, month + 1, dayOfMonth);
            tvDate.setText(currentDateStr);
            loadTodayData(); // 切换日期后重新加载该日期的数据
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void loadTodayData() {
        Executors.newSingleThreadExecutor().execute(() -> {
            DiaryRecord record = AppDatabase.getInstance(this).diaryRecordDao()
                    .getRecordByDate(FORM_ID, currentDateStr);

            existingRecord = record;

            runOnUiThread(() -> {
                if (record != null) {
                    btnSave.setText("更新成功日记");
                    try {
                        Map<String, Object> recordEntry = new Gson().fromJson(record.contentJson, new TypeToken<Map<String, Object>>(){}.getType());
                        if (recordEntry.containsKey("data")) {
                            Map<String, Object> data = (Map<String, Object>) recordEntry.get("data");
                            if (data.containsKey("success_content")) {
                                etContent.setText(String.valueOf(data.get("success_content")));
                                etContent.setSelection(etContent.getText().length()); // 光标移到最后
                            }
                        }
                    } catch (Exception e) { e.printStackTrace(); }
                } else {
                    btnSave.setText("保存成功日记");
                    etContent.setText("");
                }
            });
        });
    }

    private void saveRecord() {
        // 1. 获取输入内容，这里定义了 content 变量
        String content = etContent.getText().toString().trim();
        if (content.isEmpty()) {
            Toast.makeText(this, "哪怕写一句话也可以，不要留空哦~", Toast.LENGTH_SHORT).show();
            return;
        }

        btnSave.setEnabled(false);
        btnSave.setText("保存中...");

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                // 2. 构建数据 Map
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("success_content", content); // 这里使用了外面的 content 变量

                // 3. 【核心修复】：先保存到 GitData 文件夹的 JSON 里！
                String recordJson = com.aji.life.utils.StorageManager.saveRecordToFile(this, FORM_ID, currentDateStr, dataMap);

                if (recordJson != null) {
                    // 4. 保存到 Room 数据库
                    DiaryRecord roomRecord = existingRecord != null ? existingRecord : new DiaryRecord();
                    roomRecord.formId = FORM_ID;
                    roomRecord.timestamp = System.currentTimeMillis();
                    roomRecord.dateString = currentDateStr;
                    roomRecord.contentJson = recordJson;

                    if (existingRecord != null) {
                        AppDatabase.getInstance(this).diaryRecordDao().update(roomRecord);
                    } else {
                        AppDatabase.getInstance(this).diaryRecordDao().insert(roomRecord);
                    }

                    runOnUiThread(() -> {
                        Toast.makeText(this, "保存成功，你真棒！", Toast.LENGTH_SHORT).show();
                        finish();
                    });

                    // 5. 【新增】：自动 Push 钩子
                    if (com.aji.life.utils.SharedPrefsHelper.isAutoPushEnabled(this)) {
                        com.aji.life.utils.GitSyncManager.performSync(getApplicationContext(), new com.aji.life.utils.GitSyncManager.SyncCallback() {
                            @Override public void onSuccess(String message) {} // 静默执行，不弹提示
                            @Override public void onError(String error) {}
                        });
                    }
                }
            } catch (Exception e) {
                runOnUiThread(() -> {
                    btnSave.setEnabled(true);
                    btnSave.setText("重试保存");
                    Toast.makeText(this, "保存失败", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
}