package com.amlve.teach.ppt.layout;

import com.amlve.teach.ppt.model.draw.DrawOp;

import java.util.List;

/** 组装完成的稿件：pages 为最终 DrawOp 序列（含背景/页脚/页码），notes 与 pages 平行（可 null） */
public record AssembledDeck(List<List<DrawOp>> pages, List<String> notes) {

    public int slideCount() {
        return pages.size();
    }
}