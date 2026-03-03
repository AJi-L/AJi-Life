package com.aji.life.ui.main;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;

import com.aji.life.db.AppDatabase;
import com.aji.life.ui.adct.AdctFormActivity;
import com.aji.life.ui.health.HealthFormActivity;
import com.aji.life.R;
import com.aji.life.utils.StorageManager;

import java.util.concurrent.Executors;

public class DiaryFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_diary, container, false);

        CardView btnDaily = view.findViewById(R.id.card_diary_atopic_dermatitis);
        CardView btnAdct = view.findViewById(R.id.card_diary_adct);
        CardView btnSuccess = view.findViewById(R.id.card_diary_success_diary);

        // 跳转到每日记录 (特应性皮炎日记)
        btnDaily.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), HealthFormActivity.class);
            startActivity(intent);
        });

        // 跳转到 ADCT 周评
        btnAdct.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), AdctFormActivity.class);
            startActivity(intent);
        });

        btnSuccess.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), com.aji.life.ui.success.SuccessDiaryFormActivity.class);
            startActivity(intent);
        });

        setupLongClick(btnDaily, "aji_daily_log", "AJI每日生活与皮肤记录");
        setupLongClick(btnAdct, "aji_weekly_adct", "ADCT 特应性皮炎周评");
        setupLongClick(btnSuccess, "aji_success_diary", "小狗钱钱成功日记");

        return view;
    }

    /**
     * 统一的长按弹窗处理逻辑
     */
    private void setupLongClick(View view, String formId, String formName) {
        view.setOnLongClickListener(v -> {
            new AlertDialog.Builder(requireContext())
                    .setTitle(formName + " 操作")
                    .setItems(new String[]{"仅清空本地缓存", "清空本地及云端测试数据"}, (dialog, which) -> {
                        if (which == 0) {
                            confirmClearData(formId, formName, false);
                        } else if (which == 1) {
                            confirmClearData(formId, formName, true);
                        }
                    })
                    .show();
            return true;
        });
    }

    /**
     * 二次确认并清空数据
     */
    private void confirmClearData(String formId, String formName, boolean includeRemote) {
        String msg = includeRemote ? "确定要彻底抹除【" + formName + "】的本地和云端(Git)所有数据吗？此操作不可恢复！"
                : "确定要清空【" + formName + "】的本地缓存吗？（若云端有数据，下次同步会拉回）";

        new AlertDialog.Builder(requireContext())
                .setTitle("严重警告")
                .setMessage(msg)
                .setPositiveButton("确定清空", (dialog, which) -> {
                    if (includeRemote) {
                        Toast.makeText(requireContext(), "正在抹除云端数据...", Toast.LENGTH_SHORT).show();

                        com.aji.life.utils.GitSyncManager.clearRemoteData(requireContext(), formId, formName, new com.aji.life.utils.GitSyncManager.SyncCallback() {
                            @Override
                            public void onSuccess(String message) {
                                if (isAdded() && getActivity() != null) {
                                    getActivity().runOnUiThread(() -> Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show());
                                }
                            }
                            @Override
                            public void onError(String error) {
                                if (isAdded() && getActivity() != null) {
                                    getActivity().runOnUiThread(() -> Toast.makeText(requireContext(), error, Toast.LENGTH_LONG).show());
                                }
                            }
                        });
                    } else {
                        // 仅清空本地
                        java.util.concurrent.Executors.newSingleThreadExecutor().execute(() -> {
                            com.aji.life.db.AppDatabase.getInstance(requireContext()).diaryRecordDao().deleteByFormId(formId);
                            com.aji.life.utils.StorageManager.clearFormDirectory(requireContext(), formId);

                            requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), formName + " 本地缓存已清空", Toast.LENGTH_SHORT).show());
                        });
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }
}