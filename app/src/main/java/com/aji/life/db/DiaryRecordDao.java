package com.aji.life.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;

@Dao
public interface DiaryRecordDao {
    @Insert
    void insert(DiaryRecord record);

    @Update
    void update(DiaryRecord record);

    @Query("SELECT * FROM diary_records WHERE formId = :formId ORDER BY timestamp ASC")
    List<DiaryRecord> getRecordsByFormId(String formId);

    @Query("SELECT * FROM diary_records WHERE formId = :formId AND dateString = :date LIMIT 1")
    DiaryRecord getRecordByDate(String formId, String date);

    @Query("SELECT * FROM diary_records WHERE formId = :formId AND dateString >= :startDate AND dateString <= :endDate ORDER BY dateString DESC LIMIT 1")
    DiaryRecord getRecordByDateRange(String formId, String startDate, String endDate);

    @Query("DELETE FROM diary_records WHERE formId = :formId")
    void deleteByFormId(String formId);

    @Query("DELETE FROM diary_records")
    void deleteAll();
}