package com.aji.life.utils;

import android.content.Context;
import android.content.SharedPreferences;

public class SharedPrefsHelper {
    private static final String PREF_NAME = "aji_life_prefs";
    private static final String KEY_IS_GIT_BOUND = "is_git_bound";
    private static final String KEY_GIT_REPO_URL = "git_repo_url";
    private static final String KEY_GIT_TOKEN = "git_token";
    private static final String KEY_GIT_BRANCH = "git_branch";

    // 保存绑定状态
    public static void saveGitBinding(Context context, String url, String token, String branch) {
        SharedPreferences.Editor editor = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit();
        editor.putBoolean(KEY_IS_GIT_BOUND, true);
        editor.putString(KEY_GIT_REPO_URL, url);
        editor.putString(KEY_GIT_TOKEN, token);
        editor.putString(KEY_GIT_BRANCH, branch);
        editor.apply();
    }

    // 检查是否已绑定
    public static boolean isGitBound(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean(KEY_IS_GIT_BOUND, false);
    }

    // 获取绑定的仓库地址
    public static String getGitRepoUrl(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_GIT_REPO_URL, "未知仓库");
    }

    // 获取 Token（后续 pull/push 需要用到）
    public static String getGitToken(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_GIT_TOKEN, "");
    }

    // 清除绑定状态
    public static void clearGitBinding(Context context) {
        SharedPreferences.Editor editor = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit();
        editor.remove(KEY_IS_GIT_BOUND);
        editor.remove(KEY_GIT_REPO_URL);
        editor.remove(KEY_GIT_TOKEN);
        editor.remove(KEY_GIT_BRANCH);
        editor.apply();
    }

    public static boolean isAutoPushEnabled(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean("auto_push", true); // 默认开启
    }
    public static void setAutoPushEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean("auto_push", enabled).apply();
    }
    public static boolean isAutoPullEnabled(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean("auto_pull", true);
    }
    public static void setAutoPullEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean("auto_pull", enabled).apply();
    }
}