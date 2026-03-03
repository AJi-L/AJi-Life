package com.aji.life.db;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "diary_records")
public class DiaryRecord {
    @PrimaryKey(autoGenerate = true)
    public int id;

    public String formId;      // 日记类型，如 "atopic_dermatitis_diary"
    public long timestamp;     // 时间戳
    public String dateString;  // 日期字符串，如 "2023-10-27"
    public String contentJson; // 填写的具体表单数据 (JSON格式)
}