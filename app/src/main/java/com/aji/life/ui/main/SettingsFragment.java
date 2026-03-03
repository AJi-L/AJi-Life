package com.aji.life.ui.main;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;

import com.aji.life.R;
import com.aji.life.ui.git.GitBindingActivity;
import com.aji.life.utils.GitSyncManager;
import com.aji.life.utils.SharedPrefsHelper;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.io.File;

public class SettingsFragment extends Fragment {

    private TextView tvGitStatus;
    private CardView cardGit;

    private CardView cardSync;
    private TextView tvSyncStatus;

    private SwitchMaterial switchAutoPush;
    private SwitchMaterial switchAutoPull;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);

        tvGitStatus = view.findViewById(R.id.tv_git_status);
        cardGit = view.findViewById(R.id.card_setting_git);

        cardSync = view.findViewById(R.id.card_setting_sync);
        tvSyncStatus = view.findViewById(R.id.tv_sync_status);

        switchAutoPush = view.findViewById(R.id.switch_auto_push);
        switchAutoPull = view.findViewById(R.id.switch_auto_pull);

        cardSync.setOnClickListener(v -> performManualSync());

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshSettings();
    }

    private void refreshSettings() {
        boolean isBound = SharedPrefsHelper.isGitBound(requireContext());

        tvGitStatus.setText(isBound ? "已绑定" : "未绑定");
        tvGitStatus.setTextColor(isBound ? getResources().getColor(android.R.color.holo_green_dark) : getResources().getColor(android.R.color.darker_gray));

        cardGit.setOnClickListener(v -> {
            if (isBound) {
                showBoundInfoDialog();
            } else {
                // 注意：根据您的工程目录，请确保 GitBindingActivity 路径正确。如果它在 com.aji.life 下，可以直接写
                startActivity(new Intent(getActivity(), GitBindingActivity.class));
            }
        });

        // 1. 初始化 Switch 的状态
        switchAutoPush.setChecked(SharedPrefsHelper.isAutoPushEnabled(requireContext()));
        switchAutoPull.setChecked(SharedPrefsHelper.isAutoPullEnabled(requireContext()));

        // 2. 监听用户的切换动作，并保存到本地
        switchAutoPush.setOnCheckedChangeListener((buttonView, isChecked) -> {
            SharedPrefsHelper.setAutoPushEnabled(requireContext(), isChecked);
        });

        switchAutoPull.setOnCheckedChangeListener((buttonView, isChecked) -> {
            SharedPrefsHelper.setAutoPullEnabled(requireContext(), isChecked);
        });
    }

    private void performManualSync() {
        if (!SharedPrefsHelper.isGitBound(requireContext())) {
            Toast.makeText(requireContext(), "请先绑定 Git 仓库", Toast.LENGTH_SHORT).show();
            return;
        }
        tvSyncStatus.setText("正在同步...");
        cardSync.setEnabled(false);

        GitSyncManager.performSync(requireContext().getApplicationContext(), new GitSyncManager.SyncCallback() {
            @Override
            public void onSuccess(String message) {
                // 检查 Fragment 是否还安全依附在 Activity 上
                if (!isAdded() || getActivity() == null) return;

                getActivity().runOnUiThread(() -> {
                    tvSyncStatus.setText("刚刚同步");
                    cardSync.setEnabled(true);
                    Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onError(String error) {
                // 检查 Fragment 是否还安全依附在 Activity 上
                if (!isAdded() || getActivity() == null) return;

                getActivity().runOnUiThread(() -> {
                    tvSyncStatus.setText("同步失败");
                    cardSync.setEnabled(true);
                    Toast.makeText(getContext(), error, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void showBoundInfoDialog() {
        String repoUrl = SharedPrefsHelper.getGitRepoUrl(requireContext());
        new AlertDialog.Builder(requireContext())
                .setTitle("Git 仓库信息")
                .setMessage("当前已绑定同步仓库：\n" + repoUrl)
                .setPositiveButton("确定", null)
                .setNegativeButton("解除绑定", (dialog, which) -> {
                    new AlertDialog.Builder(requireContext())
                            .setTitle("警告")
                            .setMessage("解除绑定将清空本地未同步的数据记录，确定要解除吗？")
                            .setPositiveButton("确定解除", (d, w) -> unbindGit())
                            .setNegativeButton("取消", null)
                            .show();
                })
                .show();
    }

    private void unbindGit() {
        SharedPrefsHelper.clearGitBinding(requireContext());
        File gitDir = new File(requireContext().getFilesDir(), "GitData");
        deleteDirRecursive(gitDir);
        Toast.makeText(requireContext(), "已解除绑定并清理本地数据", Toast.LENGTH_SHORT).show();
        refreshSettings();
    }

    private boolean deleteDirRecursive(File dir) {
        if (dir != null && dir.isDirectory()) {
            File[] children = dir.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteDirRecursive(child);
                }
            }
        }
        return dir != null && dir.delete();
    }
}