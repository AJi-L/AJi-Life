// JGitHelper.java
package com.aji.life.utils;

import static com.aji.life.utils.GitSyncManager.isNetworkAvailable;

import android.content.Context;

import com.aji.life.db.AppDatabase;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.PullResult;
import org.eclipse.jgit.api.Status;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.transport.CredentialsProvider;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Executors;

public class JGitHelper {

    public static CredentialsProvider getCredentials(String token) {
        return new UsernamePasswordCredentialsProvider(token, "");
    }

    public static boolean testConnection(String repoUrl, String token) {
        try {
            Git.lsRemoteRepository()
                    .setRemote(repoUrl)
                    .setCredentialsProvider(getCredentials(token))
                    .call();
            return true;
        } catch (GitAPIException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 克隆仓库到本地
     */
    public static boolean cloneRepository(String repoUrl, String token, String branch, File localDir) {
        try {
            // 【新增逻辑】JGit clone 要求目标目录必须为空。
            // 如果目录已存在，递归清空它，为 Clone 腾出空间
            if (localDir.exists()) {
                deleteDirRecursive(localDir);
            }
            localDir.mkdirs(); // 重新创建空文件夹

            Git.cloneRepository()
                    .setURI(repoUrl)
                    .setDirectory(localDir)
                    .setBranch(branch)
                    .setCredentialsProvider(getCredentials(token))
                    .call();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 【新增方法】递归删除目录及里面的所有文件
     */
    private static boolean deleteDirRecursive(File dir) {
        if (dir.isDirectory()) {
            File[] children = dir.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteDirRecursive(child);
                }
            }
        }
        return dir.delete();
    }

    public static void commitLocalChangesPerFolder(File repoDir) throws Exception {
        try (Git git = Git.open(repoDir)) {
            Status status = git.status().call();
            if (status.isClean()) return; // 没有任何改动，直接跳过

            String[] folders = {"aji_daily_log", "aji_weekly_adct", "aji_success_diary"};
            String[] names = {"健康日报", "ADCT周评", "成功日记"};
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());

            for (int i = 0; i < folders.length; i++) {
                String folder = folders[i];
                boolean hasChangesInFolder = false;

                // 检查未暂存或未跟踪的文件中，是否包含该日记本文件夹
                for (String path : status.getUncommittedChanges()) {
                    if (path.startsWith(folder)) { hasChangesInFolder = true; break; }
                }
                for (String path : status.getUntracked()) {
                    if (path.startsWith(folder)) { hasChangesInFolder = true; break; }
                }

                if (hasChangesInFolder) {
                    // 只添加该文件夹
                    git.add().addFilepattern(folder).call();
                    String msg = String.format("Auto-sync: 更新 [%s] 数据 - %s", names[i], sdf.format(new Date()));
                    git.commit().setMessage(msg).setAuthor("AJi Life App", "sync@aji.life").call();
                }
            }

            // 兜底：如果还有其他零碎的改动（如配置等），一并提交
            status = git.status().call();
            if (!status.isClean()) {
                git.add().addFilepattern(".").call();
                git.commit().setMessage("Auto-sync: 其他更新 - " + sdf.format(new Date())).setAuthor("AJi Life App", "sync@aji.life").call();
            }
        }
    }

    /**
     * 【新增】：恢复本地被误删的文件
     * 如果用户长按清空了本地日记，这个方法会从本地 Git 历史中把它捞回来。
     */
    public static void restoreMissingFiles(File repoDir) {
        try (Git git = Git.open(repoDir)) {
            Status status = git.status().call();
            if (!status.getMissing().isEmpty()) {
                // 强制将工作区缺失的文件 checkout 出来
                git.checkout().addPaths(new ArrayList<>(status.getMissing())).call();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 【重构】：分类提交所有改动 (满足不同笔记本独立 Commit 需求)
     */
    public static void commitLocalChanges(File repoDir) {
        try (Git git = Git.open(repoDir)) {
            Status status = git.status().call();
            if (status.isClean()) return; // 没有改动直接跳过

            String[] folders = {"aji_daily_log", "aji_weekly_adct", "aji_success_diary"};
            String[] names = {"健康日报", "ADCT周评", "成功日记"};
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());

            // 1. 逐个日记本检查并独立提交
            for (int i = 0; i < folders.length; i++) {
                String folder = folders[i];
                boolean hasChanges = false;

                // 检查该文件夹下是否有新增或修改
                for (String path : status.getUncommittedChanges()) { if (path.startsWith(folder)) { hasChanges = true; break; } }
                for (String path : status.getUntracked()) { if (path.startsWith(folder)) { hasChanges = true; break; } }

                if (hasChanges) {
                    git.add().addFilepattern(folder).call();
                    String msg = String.format("Auto-sync: 更新 [%s] - %s", names[i], sdf.format(new Date()));
                    git.commit().setMessage(msg).setAuthor("AJi Life App", "sync@aji.life").call();
                }
            }

            // 2. 兜底提交 (可能有一些配置文件)
            status = git.status().call();
            if (!status.isClean()) {
                git.add().addFilepattern(".").call();
                git.commit().setMessage("Auto-sync: 其他更新 - " + sdf.format(new Date())).setAuthor("AJi Life", "sync@aji.life").call();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 【新增】：拉取 Pull
     */
    public static boolean pull(File repoDir, String token, String branch) {
        try (Git git = Git.open(repoDir)) {
            PullResult result = git.pull()
                    .setRemote("origin")
                    .setRemoteBranchName(branch)
                    .setCredentialsProvider(getCredentials(token))
                    .call();
            return result.isSuccessful();
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 【新增】：推送 Push
     */
    public static boolean push(File repoDir, String token) {
        try (Git git = Git.open(repoDir)) {
            git.push()
                    .setRemote("origin")
                    .setCredentialsProvider(getCredentials(token))
                    .call();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public static boolean commitFolderDeletion(File repoDir, String folder, String formName) {
        try (Git git = Git.open(repoDir)) {
            // 使用 rm 或 update 命令将该文件夹的删除操作暂存到 Git 索引
            try {
                git.rm().addFilepattern(folder).call();
            } catch (Exception e) {
                // Fallback: 更新已跟踪文件的状态（捕获物理删除）
                git.add().addFilepattern(folder).setUpdate(true).call();
            }

            Status status = git.status().call();
            if (status.isClean()) return true; // 如果本来就不在 Git 里，直接返回成功

            String msg = String.format("Auto-sync: 清空 [%s] 记录 - %s", formName, new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date()));
            git.commit().setMessage(msg).setAuthor("AJi Life App", "sync@aji.life").call();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 【新增】：清空远程数据（物理删除 -> Commit -> Push -> 清空 Room）
     */
    public static void clearRemoteData(Context context, String formId, String formName, GitSyncManager.SyncCallback callback) {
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