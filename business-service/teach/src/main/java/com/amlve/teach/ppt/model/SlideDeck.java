package com.amlve.teach.ppt.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 演示文稿中间表示（IR）。slides_json 落库即本对象的完整 JSON。
 * schemaVersion 当前固定 1，反序列化缺省按 1 处理。
 */
@Data
public class SlideDeck {

    public static final int CURRENT_SCHEMA_VERSION = 1;

    private Integer schemaVersion = CURRENT_SCHEMA_VERSION;

    /** 课件标题（取封面标题，用于文件命名） */
    private String title;

    private List<Slide> slides = new ArrayList<>();

    private String themeCode;
}