package com.amlve.teach.ppt.layout;

import com.amlve.teach.ppt.model.draw.DrawOp;

import java.util.List;

/**
 * 单页内容槽位产物。不含背景/页脚/页码（PageDecorator 统一追加）。
 * showPageNo 为 null 表示未显式给出，由组装层按版式与最终位置决定。
 */
public record PageContent(List<DrawOp> ops, String footer, Boolean showPageNo) {}