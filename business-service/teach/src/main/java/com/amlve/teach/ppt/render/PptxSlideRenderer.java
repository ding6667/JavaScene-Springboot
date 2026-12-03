package com.amlve.teach.ppt.render;

import com.amlve.teach.ppt.DeckStatus;
import com.amlve.teach.ppt.RenderResult;
import com.amlve.teach.ppt.layout.AssembledDeck;
import com.amlve.teach.ppt.layout.DeckAssembler;
import com.amlve.teach.ppt.model.SlideDeck;
import com.amlve.teach.ppt.theme.ThemeToken;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.springframework.stereotype.Component;

import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.UUID;

/**
 * OOXML 原生渲染：组装 → POI 绘制 → 临时文件 → 原子改名。
 * 纯内存排版 + 毫秒级落盘，零外部进程。文件失败也返回 slideCount（IR 先行落库用）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PptxSlideRenderer implements SlideRenderer {

    private final DeckAssembler assembler;

    private final OoxmlPainter painter;

    private final com.amlve.teach.config.TempProperties tempProperties;

    @Override
    public RenderResult render(SlideDeck deck, ThemeToken theme) {
        AssembledDeck assembled;
        try {
            assembled = assembler.assemble(deck, theme);
        } catch (Exception e) {
            log.error("PPT 版式组装失败: {}", e.getMessage(), e);
            return new RenderResult(null, 0, DeckStatus.RENDER_FAILED, e.getMessage());
        }
        int slideCount = assembled.slideCount();
        Path tmp = null;
        Path target = null;
        try {
            LocalDate today = LocalDate.now();
            String dateDir = String.format("%d/%02d/%02d",
                    today.getYear(), today.getMonthValue(), today.getDayOfMonth());
            Path outputDir = Paths.get(tempProperties.getCommonFile(), dateDir);
            Files.createDirectories(outputDir);
            String uuid = UUID.randomUUID().toString();
            target = outputDir.resolve(uuid + ".pptx");
            tmp = outputDir.resolve(uuid + ".pptx.tmp");
            try (XMLSlideShow ppt = painter.paint(assembled, theme);
                 OutputStream out = Files.newOutputStream(tmp)) {
                ppt.write(out);
            }
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            log.info("PPT OOXML 渲染成功: {} 页, {}", slideCount, target);
            return new RenderResult(target.toString(), slideCount, DeckStatus.OK, null);
        } catch (Exception e) {
            log.error("PPT 文件写入失败: {}", e.getMessage(), e);
            deleteQuietly(tmp);
            deleteQuietly(target);
            return new RenderResult(null, slideCount, DeckStatus.RENDER_FAILED, e.getMessage());
        }
    }

    private void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (Exception ignored) {
            // 残留清理失败不影响主流程
        }
    }
}