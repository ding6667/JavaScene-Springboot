package com.amlve.teach.ppt.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 单页幻灯片 IR。showPageNo 为 null 表示未显式给出，由组装层按版式默认 */
@Data
public class Slide {

    private LayoutType layout;

    private String title;

    private String subtitle;

    private List<Block> blocks = new ArrayList<>();

    /** 页脚左侧文字（如教材页码 P.16） */
    private String footer;

    /** 演讲者备注，写入 pptx notes */
    private String notes;

    private Boolean showPageNo;
}