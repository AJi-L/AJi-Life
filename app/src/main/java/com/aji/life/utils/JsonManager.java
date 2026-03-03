package com.aji.life.utils;

import android.content.Context;
import com.aji.life.model.FormConfig;
import com.google.gson.Gson;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class JsonManager {
    public static FormConfig getFormConfig(Context context, String fileName) {
        if (fileName == null) return null;
        try {
            InputStream is = context.getAssets().open(fileName);
            int size = is.available();
            byte[] buffer = new byte[size];
            is.read(buffer);
            is.close();
            String jsonString = new String(buffer, StandardCharsets.UTF_8);
            return new Gson().fromJson(jsonString, FormConfig.class);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}