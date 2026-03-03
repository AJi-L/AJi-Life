package com.aji.life.model;
import java.util.List;

public class FormQuestion {
    public String id;
    public String label;
    public String type; // text, date_picker, number, image, radio
    public boolean required;
    public Integer min; // 改为 Integer，方便判空
    public Integer max;
    public Integer maxLength;
    public String placeholder;
    public String defaultValue;
    public boolean isFloat;
    public String layout; // "horizontal" 或 "vertical"
    public List<Option> options; // 用于单选框
    public Boolean multiLine;
    public static class Option {
        public String label;
        public int value;
    }
}