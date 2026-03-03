package com.aji.life.utils;

import android.content.Context;
import android.net.ConnectivityManager;

import com.aji.life.db.AppDatabase;

import java.io.File;
import java.util.concurrent.Executors;

public class GitSyncManager {
    public interface SyncCallback {
        void onSuccess(String message);
        void onError(String error);
    }

    public static boolean isNetworkAvailable(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        return cm != null && cm.getActiveNetworkInfo() != null && cm.getActiveNetworkInfo().isConnected();
    }

    public static void performSync(Context context, SyncCallback callback) {
        if (!SharedPrefsHelper.isGitBound(context)) {
            callback.onError("尚未绑定 Git 仓库");
            return;
        }

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                File repoDir = new File(context.getFilesDir(), StorageManager.GIT_REPO_DIR);
                String token = SharedPrefsHelper.getGitToken(context);
                String branch = context.getSharedPreferences("aji_life_prefs", Context.MODE_PRIVATE).getString("git_branch", "main");

                // 1. 如果用户刚刚“清空本地”想要拉取云端，这个操作能强制把丢失的文件恢复出来
                JGitHelper.restoreMissingFiles(repoDir);

                // 2. 将新填写的日志 Commit 到本地 Git（离线可用，不依赖网络！）
                JGitHelper.commitLocalChanges(repoDir);

                // 3. 检查网络：如果断网，在 Commit 后直接读取本地文件重建数据库并结束。
                if (!isNetworkAvailable(context)) {
                    StorageManager.restoreDatabaseFromGit(context);
                    callback.onSuccess("离线模式：已安全存入本地版本库");
                    return;
                }

                // 4. 有网络，执行 Pull 拉取云端最新合并
                boolean pullSuccess = JGitHelper.pull(repoDir, token, branch);

                // 5. 【无论Pull成功与否】：只要有文件在，我们强制以 Git 文件夹刷新 DB。
                StorageManager.restoreDatabaseFromGit(context);

                // 6. 执行 Push 把我们刚才第2步的分类 Commit 推上去
                boolean pushSuccess = JGitHelper.push(repoDir, token);

                if (pushSuccess) {
                    callback.onSuccess("云端同步完美完成");
                } else {
                    callback.onError("Push失败：请检查Token是否有写入权限");
                }

            } catch (Exception e) {
                e.printStackTrace();
                callback.onError("同步异常: " + e.getMessage());
            }
        });
    }

    /**
     * 【新增】：清空远程数据（物理删除 -> Commit -> Push -> 清空 Room）
     */
    public static void clearRemoteData(Context context, String formId, String formName, SyncCallback callback) {
        if (!SharedPrefsHelper.isGitBound(context)) {
            callback.onError("未绑定 Git 仓库，无法清空远程");
            return;
        }

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                // 1. 清空本地 Room
                AppDatabase.getInstance(context).diaryRecordDao().deleteByFormId(formId);
                // 2. 清空本地文件缓存
                StorageManager.clearFormDirectory(context, formId);

                if (!isNetworkAvailable(context)) {
                    callback.onError("无网络，无法连接云端。本地缓存已清空。");
                    return;
                }

                File repoDir = new File(context.getFilesDir(), StorageManager.GIT_REPO_DIR);
                String token = SharedPrefsHelper.getGitToken(context);

                // 3. 将删除动作 Commit 到 Git
                JGitHelper.commitFolderDeletion(repoDir, formId, formName);

                // 4. Push 到云端
                boolean pushSuccess = JGitHelper.push(repoDir, token);

                if (pushSuccess) {
                    callback.onSuccess("云端测试数据已成功抹除");
                } else {
                    callback.onError("本地已清空，但云端同步失败，请检查网络或Token权限");
                }

            } catch (Exception e) {
                e.printStackTrace();
                callback.onError("清空远程异常: " + e.getMessage());
            }
        });
    }
}