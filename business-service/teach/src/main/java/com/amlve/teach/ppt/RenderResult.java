package com.amlve.teach.ppt;

/**
 * 渲染结果。filePath 为 {temp.commonFile}/{yyyy/MM/dd}/{UUID}.pptx 绝对路径；
 * 文件失败也携带 slideCount（IR 拆页后页数），供 IR 先行落库。
 */
public record RenderResult(String filePath, int slideCount, DeckStatus status, String errorCode) {

    public boolean hasFile() {
        return filePath != null;
    }

    public static RenderResult noContent() {
        return new RenderResult(null, 0, DeckStatus.NO_CONTENT, null);
    }
}