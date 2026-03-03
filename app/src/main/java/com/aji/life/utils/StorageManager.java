package com.aji.life.utils;

import android.content.Context;

import com.aji.life.db.AppDatabase;
import com.aji.life.db.DiaryRecord;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class StorageManager {
    // 根目录名，未来直接将此目录与 Git 绑定
    public static final String GIT_REPO_DIR = "GitData";

    public static String saveRecordToFile(Context context, String formId, String recordDate, Map<String, Object> dataMap) {
        File repoDir = new File(context.getFilesDir(), GIT_REPO_DIR);
        File formDir = new File(repoDir, formId);
        if (!formDir.exists()) formDir.mkdirs();

        // 按照记录的日期归档到月份文件，例如 "2023-10.json"
        String monthStr = recordDate.length() >= 7 ? recordDate.substring(0, 7) : "default";
        File monthFile = new File(formDir, monthStr + ".json");

        long timestamp = System.currentTimeMillis();
        RecordEntry newEntry = new RecordEntry();
        newEntry.id = String.valueOf(timestamp);
        newEntry.timestamp = timestamp;
        newEntry.date = recordDate;
        newEntry.data = dataMap;

        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        List<RecordEntry> monthlyRecords = new ArrayList<>();

        // 读取已有文件
        if (monthFile.exists()) {
            try (java.io.FileReader reader = new java.io.FileReader(monthFile)) {
                java.lang.reflect.Type listType = new TypeToken<ArrayList<RecordEntry>>(){}.getType();
                List<RecordEntry> existData = gson.fromJson(reader, listType);
                if (existData != null) monthlyRecords.addAll(existData);
            } catch (Exception e) { e.printStackTrace(); }
        }

        // 【核心修复】：如果当天已经有记录（二次修改），先移除旧的
        monthlyRecords.removeIf(record -> record.date != null && record.date.equals(recordDate));

        // 加入新记录并按日期排序
        monthlyRecords.add(newEntry);
        Collections.sort(monthlyRecords, (o1, o2) -> o1.date.compareTo(o2.date));

        // 写回文件
        try (java.io.FileWriter writer = new java.io.FileWriter(monthFile)) {
            gson.toJson(monthlyRecords, writer);
        } catch (java.io.IOException e) {
            e.printStackTrace();
            return null;
        }

        return gson.toJson(newEntry);
    }

    // JSON 文件中的数据结构定义
    public static class RecordEntry {
        public String id;
        public long timestamp;
        public String date;
        public Map<String, Object> data;
        public List<String> images = new ArrayList<>();
    }

    public static boolean clearFormDirectory(Context context, String formId) {
        File repoDir = new File(context.getFilesDir(), GIT_REPO_DIR);
        File formDir = new File(repoDir, formId);
        return deleteDirRecursive(formDir);
    }

    /**
     * 递归删除目录及里面的所有文件
     */
    private static boolean deleteDirRecursive(File dir) {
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

    public static void restoreDatabaseFromGit(Context context) {
        File repoDir = new File(context.getFilesDir(), GIT_REPO_DIR);
        AppDatabase db = AppDatabase.getInstance(context);

        // 1. 清空旧数据 (因为我们要以 Git 文件夹为最新镜像)
        db.diaryRecordDao().deleteAll();

        Gson gson = new Gson();
        String[] folders = {"aji_daily_log", "aji_weekly_adct", "aji_success_diary"};

        // 2. 遍历重建
        for (String folder : folders) {
            File dir = new File(repoDir, folder);
            if (dir.exists() && dir.isDirectory()) {
                File[] files = dir.listFiles((d, name) -> name.endsWith(".json"));
                if (files != null) {
                    for (File f : files) {
                        try (java.io.FileReader reader = new java.io.FileReader(f)) {
                            // 【极度安全的反序列化】：使用数组代替 TypeToken 避免泛型擦除崩溃
                            RecordEntry[] records = gson.fromJson(reader, RecordEntry[].class);
                            if (records != null) {
                                for (RecordEntry rec : records) {
                                    DiaryRecord dr = new DiaryRecord();
                                    dr.formId = folder;
                                    dr.timestamp = rec.timestamp;
                                    dr.dateString = rec.date;
                                    dr.contentJson = gson.toJson(rec); // 序列化单条数据存入 Room
                                    db.diaryRecordDao().insert(dr);
                                }
                            }
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
                }
            }
        }
    }
}