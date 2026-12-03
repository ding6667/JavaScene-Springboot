package com.amlve.teach.ppt.parse;

import com.amlve.common.constant.ErrorCodeConstant;
import com.amlve.common.exception.BusinessException;
import com.amlve.teach.ppt.model.Block;
import com.amlve.teach.ppt.model.LayoutType;
import com.amlve.teach.ppt.model.Slide;
import com.amlve.teach.ppt.model.SlideDeck;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 模板骨架（structure_md）→ SlideDeck，仅用于模板预览。
 * 规则：`#` 行起新页（BULLETS）、`-`/`*` 行为要点、``` 围栏为代码块、
 * 连续纯文本合并为 TextBlock；全文只有一个标题且最多一行说明时按 COVER 处理。
 */
@Component
public class SkeletonDeckBuilder {

    /** 标题识别不限制前导空格（系统模板骨架行可能带缩进） */
    private static final Pattern HEADING = Pattern.compile("^\\s*#{1,6}\\s+(.*)$");
    private static final Pattern BULLET = Pattern.compile("^(\\s*)[-*+]\\s+(.*)$");
    private static final Pattern FENCE = Pattern.compile("^\\s*```(.*)$");
    /** 四区标记（:::head / :::content / :::tail / :::interlude）：只给生成端看，预览成页时跳过 */
    private static final Pattern ZONE_MARK = Pattern.compile("^\\s*:::\\s*(head|content|tail|interlude)\\s*$",
            Pattern.CASE_INSENSITIVE);
    private static final int MAX_BULLETS = 6;

    public SlideDeck build(String structureMd, String themeCode) {
        if (!StringUtils.hasText(structureMd)) {
            throw new BusinessException(ErrorCodeConstant.PPT_THEME_TOKEN_INVALID, "骨架为空，无法预览");
        }
        String[] lines = structureMd.replace("\r\n", "\n").split("\n", -1);

        // 预扫描：标题数与非标题纯文本数（判断 COVER）
        int headingCount = 0;
        int plainCount = 0;
        for (String line : lines) {
            if (HEADING.matcher(line).matches()) {
                headingCount++;
            } else if (StringUtils.hasText(line) && !BULLET.matcher(line).matches()
                    && !FENCE.matcher(line).matches() && !ZONE_MARK.matcher(line).matches()) {
                plainCount++;
            }
        }

        List<Slide> slides = new ArrayList<>();
        if (headingCount == 1 && plainCount <= 1) {
            Slide cover = new Slide();
            cover.setLayout(LayoutType.COVER);
            String title = null;
            String subtitle = null;
            for (String line : lines) {
                Matcher heading = HEADING.matcher(line);
                if (heading.matches()) {
                    title = heading.group(1).strip();
                } else if (StringUtils.hasText(line) && !BULLET.matcher(line).matches()) {
                    subtitle = line.strip();
                }
            }
            cover.setTitle(title);
            cover.setSubtitle(subtitle);
            cover.setShowPageNo(false);
            slides.add(cover);
        } else {
            slides.addAll(buildPages(lines));
        }
        if (slides.isEmpty()) {
            throw new BusinessException(ErrorCodeConstant.PPT_THEME_TOKEN_INVALID, "骨架为空，无法预览");
        }
        SlideDeck deck = new SlideDeck();
        deck.setSchemaVersion(SlideDeck.CURRENT_SCHEMA_VERSION);
        deck.setThemeCode(themeCode);
        deck.setSlides(slides);
        deck.setTitle(slides.get(0).getTitle());
        return deck;
    }

    private List<Slide> buildPages(String[] lines) {
        List<Slide> slides = new ArrayList<>();
        Slide current = null;
        List<Block> blocks = new ArrayList<>();
        List<Block.BulletItem> bullets = new ArrayList<>();
        List<String> paragraph = new ArrayList<>();
        List<String> code = null;
        String lang = null;
        int bulletIndex = 0;

        for (String line : lines) {
            // 四区标记只给生成端看，预览不渲染
            if (ZONE_MARK.matcher(line).matches()) {
                continue;
            }
            Matcher fence = FENCE.matcher(line);
            if (fence.matches()) {
                if (code == null) {
                    flushParagraph(blocks, paragraph);
                    flushBullets(blocks, bullets);
                    code = new ArrayList<>();
                    lang = fence.group(1).strip();
                } else {
                    if (!code.isEmpty()) {
                        blocks.add(new Block.CodeBlock(lang, new ArrayList<>(code), null));
                    }
                    code = null;
                    lang = null;
                }
                continue;
            }
            if (code != null) {
                code.add(line);
                continue;
            }
            Matcher heading = HEADING.matcher(line);
            if (heading.matches()) {
                flushParagraph(blocks, paragraph);
                flushBullets(blocks, bullets);
                if (current != null) {
                    current.setBlocks(new ArrayList<>(blocks));
                    slides.add(current);
                }
                blocks = new ArrayList<>();
                current = new Slide();
                current.setLayout(LayoutType.BULLETS);
                current.setTitle(heading.group(1).strip());
                bulletIndex = 0;
                continue;
            }
            Matcher bullet = BULLET.matcher(line);
            if (bullet.matches()) {
                flushParagraph(blocks, paragraph);
                String text = bullet.group(2).strip();
                if (!text.isEmpty()) {
                    int indent = bullet.group(1).length();
                    bullets.add(new Block.BulletItem(text, Math.max(9 - bulletIndex, 1), indent >= 2 ? 2 : 1));
                    bulletIndex++;
                }
                continue;
            }
            if (!StringUtils.hasText(line)) {
                flushParagraph(blocks, paragraph);
                continue;
            }
            flushBullets(blocks, bullets);
            paragraph.add(line.strip());
        }
        flushParagraph(blocks, paragraph);
        flushBullets(blocks, bullets);
        if (current == null) {
            // 无标题的纯文本：以首行 30 字为标题起一页
            String first = blocks.isEmpty() ? null : firstText(blocks);
            if (first == null) {
                return slides;
            }
            current = new Slide();
            current.setLayout(LayoutType.BULLETS);
            current.setTitle(first.length() > 30 ? first.substring(0, 30) : first);
        }
        current.setBlocks(new ArrayList<>(blocks));
        slides.add(current);
        return slides;
    }

    private String firstText(List<Block> blocks) {
        for (Block block : blocks) {
            if (block instanceof Block.TextBlock text) {
                return text.text();
            }
            if (block instanceof Block.BulletBlock b && !b.items().isEmpty()) {
                return b.items().get(0).text();
            }
        }
        return null;
    }

    private void flushParagraph(List<Block> blocks, List<String> paragraph) {
        if (!paragraph.isEmpty()) {
            blocks.add(new Block.TextBlock(String.join("\n", paragraph)));
            paragraph.clear();
        }
    }

    private void flushBullets(List<Block> blocks, List<Block.BulletItem> bullets) {
        if (!bullets.isEmpty()) {
            List<Block.BulletItem> items = bullets.size() > MAX_BULLETS
                    ? new ArrayList<>(bullets.subList(0, MAX_BULLETS)) : new ArrayList<>(bullets);
            blocks.add(new Block.BulletBlock(items));
            bullets.clear();
        }
    }
}
