package com.amlve.teach.util;

import org.springframework.util.StringUtils;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Paths;

/**
 * PPT 就绪状态判定：列表、详情、下载三处共用同一口径。
 * 新链路以 IR（slides_json）为课件内容的存在性依据，文件是否存在决定「已就绪」。
 */
public final class PptAvailabilityUtil {

    /** 无课件内容：slides_json 为空（当初生成时 PPT 开关没开） */
    public static final int STATUS_NONE = 0;

    /** 有课件 IR、文件未产出：渲染失败或文件已被清理 */
    public static final int STATUS_CONTENT_ONLY = 1;

    /** 文件就绪：pptx_url 指向的文件真实存在，可直接读取 */
    public static final int STATUS_READY = 2;

    private PptAvailabilityUtil() {
    }

    /**
     * pptx_url 是否指向可读文件。
     * 路径非法、无访问权限、文件已被清理一律按「不可用」处理，
     * 由下载接口用 slides_json 现场补生成。
     */
    public static boolean isFileReady(String pptxUrl) {
        if (!StringUtils.hasText(pptxUrl)) {
            return false;
        }
        try {
            return Files.exists(Paths.get(pptxUrl));
        } catch (InvalidPathException | SecurityException e) {
            return false;
        }
    }

    /**
     * 归并为三态：文件就绪优先，其次看是否有 IR。
     *
     * @param hasIr   是否存在可渲染的 IR（slides_json 非空且可解析）
     * @param pptxUrl PPT 文件路径（库里的 pptx_url，可能是死链）
     */
    public static int resolve(boolean hasIr, String pptxUrl) {
        if (isFileReady(pptxUrl)) {
            return STATUS_READY;
        }
        return hasIr ? STATUS_CONTENT_ONLY : STATUS_NONE;
    }
}
