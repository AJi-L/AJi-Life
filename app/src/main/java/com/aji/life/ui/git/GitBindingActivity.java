package com.aji.life.ui.git;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.aji.life.R;
import com.aji.life.utils.JGitHelper;
import com.aji.life.utils.SharedPrefsHelper;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class GitBindingActivity extends AppCompatActivity {

    private RadioGroup rgPlatform;
    private RadioButton rbGithub;
    private EditText etToken, etBranch;
    private Spinner spinnerRepos;
    private Button btnFetch, btnBind;

    private List<String> repoUrls = new ArrayList<>();
    private List<String> repoNames = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_git_binding);

        rgPlatform = findViewById(R.id.rg_platform);
        rbGithub = findViewById(R.id.rb_github);
        etToken = findViewById(R.id.et_token);
        etBranch = findViewById(R.id.et_branch);
        spinnerRepos = findViewById(R.id.spinner_repos);
        btnFetch = findViewById(R.id.btn_fetch_repos);
        btnBind = findViewById(R.id.btn_bind_and_clone);

        // 获取仓库列表
        btnFetch.setOnClickListener(v -> fetchRepositories());

        // 绑定并初始化 (测试连接并 Clone)
        btnBind.setOnClickListener(v -> bindAndClone());
    }

    private void fetchRepositories() {
        String token = etToken.getText().toString().trim();
        if (token.isEmpty()) {
            Toast.makeText(this, "请输入 Token", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean isGitHub = rbGithub.isChecked();
        String apiUrl = isGitHub ? "https://api.github.com/user/repos?sort=updated" :
                "https://gitee.com/api/v5/user/repos?access_token=" + token + "&sort=updated";

        btnFetch.setText("获取中...");
        btnFetch.setEnabled(false);

        Executors.newSingleThreadExecutor().execute(() -> {
            OkHttpClient client = new OkHttpClient();
            Request.Builder requestBuilder = new Request.Builder().url(apiUrl);

            // GitHub 推荐放在 Header 中
            if (isGitHub) {
                requestBuilder.addHeader("Authorization", "token " + token);
                requestBuilder.addHeader("Accept", "application/vnd.github.v3+json");
            }

            try (Response response = client.newCall(requestBuilder.build()).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String json = response.body().string();
                    parseReposJson(json);
                } else {
                    showToast("获取失败，请检查 Token。Code: " + response.code());
                }
            } catch (IOException e) {
                showToast("网络请求异常: " + e.getMessage());
            }
            runOnUiThread(() -> {
                btnFetch.setText("获取仓库列表");
                btnFetch.setEnabled(true);
            });
        });
    }

    private void parseReposJson(String json) {
        repoNames.clear();
        repoUrls.clear();
        try {
            JsonArray jsonArray = JsonParser.parseString(json).getAsJsonArray();
            for (int i = 0; i < jsonArray.size(); i++) {
                JsonObject repo = jsonArray.get(i).getAsJsonObject();
                repoNames.add(repo.get("full_name").getAsString()); // 如: aji/aji-life-data
                repoUrls.add(repo.get("clone_url").getAsString());  // 如: https://github.com/aji/aji-life-data.git
            }

            runOnUiThread(() -> {
                ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, repoNames);
                spinnerRepos.setAdapter(adapter);
                if (!repoNames.isEmpty()) {
                    Toast.makeText(this, "获取成功，共 " + repoNames.size() + " 个仓库", Toast.LENGTH_SHORT).show();
                }
            });
        } catch (Exception e) {
            showToast("解析数据异常");
        }
    }

    private void bindAndClone() {
        int selectedIndex = spinnerRepos.getSelectedItemPosition();
        if (selectedIndex == -1 || repoUrls.isEmpty()) {
            Toast.makeText(this, "请先获取并选择一个仓库", Toast.LENGTH_SHORT).show();
            return;
        }

        String repoUrl = repoUrls.get(selectedIndex);
        String token = etToken.getText().toString().trim();
        String branch = etBranch.getText().toString().trim();
        if (branch.isEmpty()) branch = "main";

        btnBind.setText("正在连接并初始化...");
        btnBind.setEnabled(false);

        final String finalBranch = branch;

        Executors.newSingleThreadExecutor().execute(() -> {
            // 步骤4：测试连接 (git ls-remote)
            boolean canConnect = JGitHelper.testConnection(repoUrl, token);
            if (!canConnect) {
                showToast("连接仓库失败，请检查 Token 权限或仓库地址");
                resetBindButton();
                return;
            }

            // 测试成功，开始 Clone
            File localGitDir = new File(getFilesDir(), "GitData"); // 我们之前设计存储数据的目录
            boolean isCloned = JGitHelper.cloneRepository(repoUrl, token, finalBranch, localGitDir);

            if (isCloned) {
                SharedPrefsHelper.saveGitBinding(GitBindingActivity.this, repoUrl, token, finalBranch);
                showToast("绑定并初始化成功！");
                runOnUiThread(this::finish); // 成功后关闭页面
            } else {
                showToast("Clone 失败，请检查分支名称是否存在或目录权限");
                resetBindButton();
            }
        });
    }

    private void showToast(String msg) {
        runOnUiThread(() -> Toast.makeText(GitBindingActivity.this, msg, Toast.LENGTH_LONG).show());
    }

    private void resetBindButton() {
        runOnUiThread(() -> {
            btnBind.setText("测试连接并初始化 (Clone)");
            btnBind.setEnabled(true);
        });
    }
}