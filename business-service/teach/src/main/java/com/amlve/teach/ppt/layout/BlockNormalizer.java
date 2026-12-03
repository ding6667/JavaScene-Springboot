package com.amlve.teach.ppt.layout;

import com.amlve.teach.ppt.model.Block;
import com.amlve.teach.ppt.model.LayoutType;
import com.amlve.teach.ppt.model.Slide;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Block × Layout 兼容矩阵的唯一实现（设计文档 3.7）。
 * 解析层不因版式丢弃 Block；渲染器不得再写第二套降级逻辑。
 * 输出为各版式的规范化槽位序列，渲染器按类型/顺序消费。
 */
@Slf4j
@Component
public class BlockNormalizer {

    private static final int MAX_ITEMS = 6;

    /**
     * 归一化。loggedTypes 为 deck 级集合：忽略类 Block 每种类型只记一次 debug。
     * COVER 忽略所有 blocks；其余版式按矩阵转换。
     */
    public Slide normalize(Slide slide, Set<String> loggedTypes) {
        Slide normalized = new Slide();
        normalized.setLayout(slide.getLayout());
        normalized.setTitle(slide.getTitle());
        normalized.setSubtitle(slide.getSubtitle());
        normalized.setFooter(slide.getFooter());
        normalized.setNotes(slide.getNotes());
        normalized.setShowPageNo(slide.getShowPageNo());
        normalized.setBlocks(normalizeBlocks(slide.getLayout(), slide.getBlocks(), loggedTypes));
        return normalized;
    }

    private List<Block> normalizeBlocks(LayoutType layout, List<Block> blocks, Set<String> loggedTypes) {
        List<Block> source = blocks == null ? List.of() : blocks;
        if (layout == LayoutType.COVER) {
            if (!source.isEmpty()) {
                log.warn("COVER 版式忽略全部 {} 个正文块（封面内容只来自 title/subtitle/footer）", source.size());
            }
            return new ArrayList<>();
        }
        return switch (layout) {
            case AGENDA -> agenda(source, loggedTypes);
            case DEFINITION -> definition(source, loggedTypes);
            case RULE -> rule(source, loggedTypes);
            case CODE -> code(source, loggedTypes);
            case COMPARE -> compare(source, loggedTypes);
            case MISTAKE -> mistake(source, loggedTypes);
            case QUIZ -> quiz(source, loggedTypes);
            case SUMMARY -> summary(source, loggedTypes);
            default -> bullets(source, loggedTypes);
        };
    }

    // ==================== 各版式 ====================

    /** AGENDA：全部转要点，合并为一个 BulletBlock（≤6 条） */
    private List<Block> agenda(List<Block> blocks, Set<String> logged) {
        List<Block.BulletItem> items = new ArrayList<>();
        for (Block block : blocks) {
            switch (block) {
                case Block.BulletBlock b -> items.addAll(b.items());
                case Block.TextBlock b -> items.add(new Block.BulletItem(b.text()));
                case Block.FormulaBlock b -> items.add(new Block.BulletItem(formulaText(b)));
                default -> ignore(block, logged);
            }
        }
        List<Block> result = new ArrayList<>();
        if (!items.isEmpty()) {
            result.add(new Block.BulletBlock(capItems(items)));
        }
        return result;
    }

    /** DEFINITION：[定义正文 Text?, 类比 Quote?, 要点 Bullet?] */
    private List<Block> definition(List<Block> blocks, Set<String> logged) {
        String definition = null;
        String quote = null;
        String quoteCite = null;
        List<Block.BulletItem> items = new ArrayList<>();
        for (Block block : blocks) {
            switch (block) {
                case Block.TextBlock b -> {
                    if (definition == null) {
                        definition = b.text();
                    } else {
                        items.add(new Block.BulletItem(b.text()));
                    }
                }
                case Block.QuoteBlock b -> {
                    if (quote == null) {
                        quote = b.text();
                        quoteCite = b.cite();
                    } else {
                        items.add(new Block.BulletItem(quoteText(b)));
                    }
                }
                case Block.BulletBlock b -> items.addAll(b.items());
                case Block.CodeBlock b -> items.add(new Block.BulletItem(codeText(b)));
                case Block.TableBlock b -> items.addAll(tableItems(b));
                case Block.FormulaBlock b -> {
                    if (definition == null) {
                        definition = formulaText(b);
                    } else {
                        items.add(new Block.BulletItem(formulaText(b)));
                    }
                }
                default -> ignore(block, logged);
            }
        }
        List<Block> result = new ArrayList<>();
        if (definition != null) {
            result.add(new Block.TextBlock(definition));
        }
        if (quote != null) {
            result.add(new Block.QuoteBlock(quote, quoteCite));
        }
        if (!items.isEmpty()) {
            result.add(new Block.BulletBlock(capItems(items)));
        }
        return result;
    }

    /** RULE：[语法条 Code?, 要点 Bullet?, 最小示例 Code?]；首个 Code 进语法条、第二个进示例 */
    private List<Block> rule(List<Block> blocks, Set<String> logged) {
        List<String> syntax = null;
        List<String> example = null;
        List<Block.BulletItem> items = new ArrayList<>();
        for (Block block : blocks) {
            switch (block) {
                case Block.CodeBlock b -> {
                    if (syntax == null) {
                        syntax = b.lines();
                    } else if (example == null) {
                        example = b.lines();
                    } else {
                        items.add(new Block.BulletItem(codeText(b)));
                    }
                }
                case Block.BulletBlock b -> items.addAll(b.items());
                case Block.TextBlock b -> {
                    if (syntax == null) {
                        syntax = List.of(b.text());
                    } else {
                        items.add(new Block.BulletItem(b.text()));
                    }
                }
                case Block.TableBlock b -> items.addAll(tableItems(b));
                case Block.QuoteBlock b -> items.add(new Block.BulletItem(quoteText(b)));
                case Block.FormulaBlock b -> items.add(new Block.BulletItem(formulaText(b)));
                default -> ignore(block, logged);
            }
        }
        List<Block> result = new ArrayList<>();
        if (syntax != null) {
            result.add(new Block.CodeBlock(null, syntax, null));
        }
        if (!items.isEmpty()) {
            result.add(new Block.BulletBlock(capItems(items)));
        }
        if (example != null) {
            result.add(new Block.CodeBlock(null, example, null));
        }
        return result;
    }

    /** CODE：[说明 Text?, 代码 Code(合并)?, 讲解 Bullet?] */
    private List<Block> code(List<Block> blocks, Set<String> logged) {
        String description = null;
        List<String> lines = new ArrayList<>();
        String lang = null;
        String caption = null;
        List<Block.BulletItem> items = new ArrayList<>();
        for (Block block : blocks) {
            switch (block) {
                case Block.CodeBlock b -> {
                    lines.addAll(b.lines());
                    if (lang == null) {
                        lang = b.lang();
                    }
                    if (caption == null) {
                        caption = b.caption();
                    }
                }
                case Block.TextBlock b -> {
                    if (description == null) {
                        description = b.text();
                    } else {
                        items.add(new Block.BulletItem(b.text()));
                    }
                }
                case Block.BulletBlock b -> items.addAll(b.items());
                case Block.TableBlock b -> items.addAll(tableItems(b));
                case Block.FormulaBlock b -> {
                    if (description == null) {
                        description = formulaText(b);
                    } else {
                        items.add(new Block.BulletItem(formulaText(b)));
                    }
                }
                default -> ignore(block, logged);
            }
        }
        List<Block> result = new ArrayList<>();
        if (description != null) {
            result.add(new Block.TextBlock(description));
        }
        if (!lines.isEmpty()) {
            result.add(new Block.CodeBlock(lang, lines, caption));
        }
        if (!items.isEmpty()) {
            result.add(new Block.BulletBlock(capItems(items)));
        }
        return result;
    }

    /** COMPARE：表格模式 [Table, Quote?]；双栏模式 [左 Bullet, 右 Bullet, Quote?] */
    private List<Block> compare(List<Block> blocks, Set<String> logged) {
        Block.TableBlock table = null;
        List<Block.BulletItem> left = new ArrayList<>();
        List<Block.BulletItem> right = new ArrayList<>();
        String conclusion = null;
        boolean leftDone = false;
        for (Block block : blocks) {
            switch (block) {
                case Block.TableBlock b -> {
                    if (table == null) {
                        table = b;
                    } else {
                        left.addAll(tableItems(b));
                    }
                }
                case Block.BulletBlock b -> {
                    if (!leftDone) {
                        left.addAll(b.items());
                        leftDone = true;
                    } else {
                        right.addAll(b.items());
                    }
                }
                case Block.TextBlock b -> {
                    if (!leftDone) {
                        left.add(new Block.BulletItem(b.text()));
                    } else {
                        right.add(new Block.BulletItem(b.text()));
                    }
                }
                case Block.QuoteBlock b -> {
                    if (conclusion == null) {
                        conclusion = quoteText(b);
                    } else {
                        right.add(new Block.BulletItem(quoteText(b)));
                    }
                }
                case Block.FormulaBlock b -> right.add(new Block.BulletItem(formulaText(b)));
                default -> ignore(block, logged);
            }
        }
        List<Block> result = new ArrayList<>();
        if (table != null) {
            result.add(table);
            // 表格模式下要点并入结论行之后没有槽位，丢弃记 debug
            if (!left.isEmpty() || !right.isEmpty()) {
                log.debug("COMPARE 表格模式忽略要点块");
            }
        } else {
            if (left.isEmpty() && !right.isEmpty()) {
                left = right;
                right = new ArrayList<>();
            }
            if (!left.isEmpty() && right.isEmpty() && left.size() > 4) {
                // 单块要点按顺序分左右栏
                int half = (left.size() + 1) / 2;
                right = new ArrayList<>(left.subList(half, left.size()));
                left = new ArrayList<>(left.subList(0, half));
            }
            result.add(new Block.BulletBlock(capItems(left, 4)));
            result.add(new Block.BulletBlock(capItems(right, 4)));
        }
        if (conclusion != null) {
            result.add(new Block.QuoteBlock(conclusion, null));
        }
        return result;
    }

    /** MISTAKE：[错误内容(Code|Text)?, 正确内容(Code|Text)?, 原因 Text?]，按顺序填槽 */
    private List<Block> mistake(List<Block> blocks, Set<String> logged) {
        List<Block> converted = new ArrayList<>();
        for (Block block : blocks) {
            switch (block) {
                case Block.CodeBlock b -> converted.add(b);
                case Block.TextBlock b -> converted.add(b);
                case Block.BulletBlock b -> converted.add(new Block.TextBlock(bulletsText(b)));
                case Block.QuoteBlock b -> converted.add(new Block.TextBlock(quoteText(b)));
                case Block.TableBlock b -> converted.add(new Block.TextBlock(bulletsText(new Block.BulletBlock(tableItems(b)))));
                case Block.FormulaBlock b -> converted.add(new Block.TextBlock(formulaText(b)));
                default -> ignore(block, logged);
            }
        }
        List<Block> result = new ArrayList<>();
        if (!converted.isEmpty()) {
            result.add(converted.get(0));
        }
        if (converted.size() > 1) {
            result.add(converted.get(1));
        }
        if (converted.size() > 2) {
            StringBuilder cause = new StringBuilder();
            for (int i = 2; i < converted.size(); i++) {
                Block block = converted.get(i);
                String text = block instanceof Block.TextBlock t ? t.text()
                        : block instanceof Block.CodeBlock c ? codeText(c) : "";
                if (!text.isEmpty()) {
                    if (cause.length() > 0) {
                        cause.append('；');
                    }
                    cause.append(text);
                }
            }
            if (cause.length() > 0) {
                result.add(new Block.TextBlock(cause.toString()));
            }
        }
        return result;
    }

    /** QUIZ：[题干 Text, 选项 Bullet] 成对序列，最多 3 题 */
    private List<Block> quiz(List<Block> blocks, Set<String> logged) {
        List<Block> result = new ArrayList<>();
        int questions = 0;
        String pendingStem = null;
        for (Block block : blocks) {
            if (questions >= 3) {
                log.debug("QUIZ 超过 3 题，丢弃多余块");
                break;
            }
            switch (block) {
                case Block.TextBlock b -> {
                    if (pendingStem != null) {
                        result.add(new Block.TextBlock(pendingStem));
                        questions++;
                        if (questions >= 3) {
                            pendingStem = null;
                            break;
                        }
                    }
                    pendingStem = b.text();
                }
                case Block.BulletBlock b -> {
                    if (pendingStem != null) {
                        result.add(new Block.TextBlock(pendingStem));
                        pendingStem = null;
                    }
                    result.add(b);
                    questions++;
                }
                case Block.CodeBlock b -> {
                    if (pendingStem == null) {
                        pendingStem = codeText(b);
                    }
                }
                case Block.FormulaBlock b -> {
                    if (pendingStem == null) {
                        pendingStem = formulaText(b);
                    }
                }
                default -> ignore(block, logged);
            }
        }
        if (pendingStem != null && questions < 3) {
            result.add(new Block.TextBlock(pendingStem));
        }
        return result;
    }

    /** SUMMARY：[回顾 Bullet?, 金句 Quote?, 下节预告 Text?] */
    private List<Block> summary(List<Block> blocks, Set<String> logged) {
        List<Block.BulletItem> items = new ArrayList<>();
        String motto = null;
        String next = null;
        for (Block block : blocks) {
            switch (block) {
                case Block.BulletBlock b -> items.addAll(b.items());
                case Block.QuoteBlock b -> {
                    if (motto == null) {
                        motto = b.text();
                    } else {
                        items.add(new Block.BulletItem(quoteText(b)));
                    }
                }
                case Block.TextBlock b -> {
                    if (next == null) {
                        next = b.text();
                    } else {
                        items.add(new Block.BulletItem(b.text()));
                    }
                }
                case Block.FormulaBlock b -> items.add(new Block.BulletItem(formulaText(b)));
                default -> ignore(block, logged);
            }
        }
        List<Block> result = new ArrayList<>();
        if (!items.isEmpty()) {
            result.add(new Block.BulletBlock(capItems(items, 4)));
        }
        if (motto != null) {
            result.add(new Block.QuoteBlock(motto, null));
        }
        if (next != null) {
            result.add(new Block.TextBlock(next));
        }
        return result;
    }

    /** BULLETS：一切转要点合并（≤15 条 = 3 页 × 5 条上限） */
    private List<Block> bullets(List<Block> blocks, Set<String> logged) {
        List<Block.BulletItem> items = new ArrayList<>();
        for (Block block : blocks) {
            switch (block) {
                case Block.BulletBlock b -> items.addAll(b.items());
                case Block.TextBlock b -> items.add(new Block.BulletItem(b.text()));
                case Block.CodeBlock b -> items.add(new Block.BulletItem(codeText(b)));
                case Block.TableBlock b -> items.addAll(tableItems(b));
                case Block.QuoteBlock b -> items.add(new Block.BulletItem(quoteText(b)));
                case Block.FormulaBlock b -> items.add(new Block.BulletItem(formulaText(b)));
                default -> ignore(block, logged);
            }
        }
        List<Block> result = new ArrayList<>();
        if (!items.isEmpty()) {
            if (items.size() > 15) {
                log.debug("BULLETS 要点超过拆页上限容量，截断 {} -> 15", items.size());
                items = items.subList(0, 15);
            }
            result.add(new Block.BulletBlock(items));
        }
        return result;
    }

    // ==================== 转换规则（3.7） ====================

    private void ignore(Block block, Set<String> logged) {
        if (block instanceof Block.ImageBlock) {
            if (logged.add("image")) {
                log.debug("ImageBlock 本期渲染层忽略（不产出 ImageOp）");
            }
            return;
        }
        if (logged.add(block.type())) {
            log.debug("版式忽略 Block 类型 [{}]", block.type());
        }
    }

    private String codeText(Block.CodeBlock block) {
        return String.join("\n", block.lines());
    }

    private String quoteText(Block.QuoteBlock block) {
        String text = "「" + block.text() + "」";
        return block.cite() != null && !block.cite().isBlank() ? text + " —— " + block.cite() : text;
    }

    private String formulaText(Block.FormulaBlock block) {
        return block.fallbackText() != null && !block.fallbackText().isBlank()
                ? block.fallbackText() : block.latex();
    }

    private String bulletsText(Block.BulletBlock block) {
        List<String> texts = block.items().stream().limit(6).map(Block.BulletItem::text).toList();
        return String.join("；", texts);
    }

    /** TableBlock → BulletBlock：每行一条 {header[i]}：{cell[i]}，跳过空列，最多 6 条 */
    private List<Block.BulletItem> tableItems(Block.TableBlock table) {
        List<Block.BulletItem> items = new ArrayList<>();
        for (List<String> row : table.rows()) {
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < Math.min(row.size(), table.headers().size()); i++) {
                String cell = row.get(i);
                if (cell == null || cell.isBlank()) {
                    continue;
                }
                if (text.length() > 0) {
                    text.append('；');
                }
                text.append(table.headers().get(i)).append('：').append(cell);
            }
            if (text.length() > 0) {
                items.add(new Block.BulletItem(text.toString()));
            }
            if (items.size() >= MAX_ITEMS) {
                break;
            }
        }
        return items;
    }

    private List<Block.BulletItem> capItems(List<Block.BulletItem> items) {
        return capItems(items, MAX_ITEMS);
    }

    /** 超上限按 weight 降序保留，恢复原始相对顺序 */
    private List<Block.BulletItem> capItems(List<Block.BulletItem> items, int max) {
        if (items.size() <= max) {
            return items;
        }
        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            indexes.add(i);
        }
        indexes.sort(Comparator.comparingInt((Integer i) -> items.get(i).weight()).reversed());
        Set<Integer> kept = new HashSet<>(indexes.subList(0, max));
        List<Block.BulletItem> result = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            if (kept.contains(i)) {
                result.add(items.get(i));
            }
        }
        return result;
    }
}