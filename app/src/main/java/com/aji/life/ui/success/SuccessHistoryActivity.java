package com.aji.life.ui.success;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aji.life.R;
import com.aji.life.db.AppDatabase;
import com.aji.life.db.DiaryRecord;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

public class SuccessHistoryActivity extends AppCompatActivity {

    private RecyclerView rvList;
    private SuccessAdapter adapter;
    private List<DiaryRecord> records = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_success_history);

        rvList = findViewById(R.id.rv_success_list);
        rvList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new SuccessAdapter();
        rvList.setAdapter(adapter);

        loadData();
    }

    private void loadData() {
        Executors.newSingleThreadExecutor().execute(() -> {
            records = AppDatabase.getInstance(this).diaryRecordDao().getRecordsByFormId("aji_success_diary");
            // 倒序排列，最新的日期在最上面
            Collections.sort(records, (o1, o2) -> o2.dateString.compareTo(o1.dateString));
            runOnUiThread(() -> adapter.notifyDataSetChanged());
        });
    }

    private class SuccessAdapter extends RecyclerView.Adapter<SuccessAdapter.ViewHolder> {
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_success_record, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            DiaryRecord record = records.get(position);
            holder.tvDate.setText(record.dateString);

            StringBuilder contentBuilder = new StringBuilder();
            try {
                Map<String, Object> map = new Gson().fromJson(record.contentJson, new TypeToken<Map<String, Object>>(){}.getType());
                if (map.containsKey("data")) {
                    Map<String, Object> data = (Map<String, Object>) map.get("data");

                    // 【关键修改】：优先读取新版富文本的 success_content
                    if (data.containsKey("success_content") && data.get("success_content") != null) {
                        contentBuilder.append(data.get("success_content").toString());
                    }
                    // 兼容旧版基于 JSON 配置产生的数据
                    else {
                        for (int i = 1; i <= 5; i++) {
                            String key = "success_" + i;
                            if (data.containsKey(key) && data.get(key) != null && !data.get(key).toString().trim().isEmpty()) {
                                contentBuilder.append(i).append(". ").append(data.get(key).toString().trim()).append("\n");
                            }
                        }
                        if (data.containsKey("success_more") && data.get("success_more") != null && !data.get("success_more").toString().trim().isEmpty()) {
                            contentBuilder.append("✨附加: ").append(data.get("success_more").toString().trim()).append("\n");
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }

            String text = contentBuilder.toString().trim();
            holder.tvContent.setText(text.isEmpty() ? "没有记录具体内容" : text);
        }

        @Override
        public int getItemCount() { return records.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvDate, tvContent;
            ViewHolder(View itemView) {
                super(itemView);
                tvDate = itemView.findViewById(R.id.tv_date);
                tvContent = itemView.findViewById(R.id.tv_content);
            }
        }
    }
}