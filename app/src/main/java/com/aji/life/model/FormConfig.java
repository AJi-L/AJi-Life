package com.aji.life.model;
import java.util.List;

public class FormConfig {
    public String formId;
    public String formName;
    public String version;
    public String description;
    public List<FormPage> pages; // 兼容旧版有 pages 的情况
    public List<FormQuestion> questions; // 新版直接在根目录配置 questions
}