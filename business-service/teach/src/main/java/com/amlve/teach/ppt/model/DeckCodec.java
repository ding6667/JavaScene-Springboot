package com.amlve.teach.ppt.model;

import com.amlve.common.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;

/**
 * SlideDeck ⇄ JSON。写 schemaVersion=1，读缺省按 1 处理。
 * 读取按 3.5 字段级容错执行：schema 是理想形态，运行时不因单字段问题丢整单。
 * slides_json 只存完整 SlideDeck JSON，不存 Dify 原始 slides 数组。
 */
@Slf4j
public final class DeckCodec {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final int MAX_BULLET_ITEMS = 6;
    private static final int MAX_CODE_LINES = 18;
    private static final int MAX_TABLE_COLS = 4;
    private static final int MAX_TABLE_ROWS = 8;

    private DeckCodec() {
    }

    // ==================== 写 ====================

    /** 紧凑 JSON（不 pretty），NON_NULL 语义：null 字段不写 */
    public static String toJson(SlideDeck deck) {
        ObjectNode root = MAPPER.createObjectNode();
        root.put("schemaVersion", deck.getSchemaVersion() == null
                ? SlideDeck.CURRENT_SCHEMA_VERSION : deck.getSchemaVersion());
        if (deck.getTitle() != null) {
            root.put("title", deck.getTitle());
        }
        if (deck.getThemeCode() != null) {
            root.put("themeCode", deck.getThemeCode());
        }
        ArrayNode slides = root.putArray("slides");
        for (Slide slide : deck.getSlides()) {
            slides.add(writeSlide(slide));
        }
        return root.toString();
    }

    private static ObjectNode writeSlide(Slide slide) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("layout", slide.getLayout().name());
        node.put("title", slide.getTitle());
        putIfNotNull(node, "subtitle", slide.getSubtitle());
        putIfNotNull(node, "footer", slide.getFooter());
        putIfNotNull(node, "notes", slide.getNotes());
        if (slide.getShowPageNo() != null) {
            node.put("showPageNo", slide.getShowPageNo());
        }
        if (slide.getBlocks() != null && !slide.getBlocks().isEmpty()) {
            ArrayNode blocks = node.putArray("blocks");
            for (Block block : slide.getBlocks()) {
                blocks.add(writeBlock(block));
            }
        }
        return node;
    }

    private static ObjectNode writeBlock(Block block) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", block.type());
        switch (block) {
            case Block.TextBlock b -> node.put("text", b.text());
            case Block.BulletBlock b -> {
                ArrayNode items = node.putArray("items");
                for (Block.BulletItem item : b.items()) {
                    ObjectNode itemNode = items.addObject();
                    itemNode.put("text", item.text());
                    itemNode.put("weight", item.weight());
                    itemNode.put("level", item.level());
                }
            }
            case Block.CodeBlock b -> {
                putIfNotNull(node, "lang", b.lang());
                putIfNotNull(node, "caption", b.caption());
                ArrayNode lines = node.putArray("lines");
                b.lines().forEach(lines::add);
            }
            case Block.TableBlock b -> {
                ArrayNode headers = node.putArray("headers");
                b.headers().forEach(headers::add);
                ArrayNode rows = node.putArray("rows");
                for (List<String> row : b.rows()) {
                    ArrayNode rowNode = rows.addArray();
                    row.forEach(rowNode::add);
                }
            }
            case Block.QuoteBlock b -> {
                node.put("text", b.text());
                putIfNotNull(node, "cite", b.cite());
            }
            case Block.ImageBlock b -> {
                node.put("src", b.src());
                putIfNotNull(node, "alt", b.alt());
                putIfNotNull(node, "caption", b.caption());
            }
            case Block.FormulaBlock b -> {
                node.put("latex", b.latex());
                putIfNotNull(node, "fallbackText", b.fallbackText());
            }
        }
        return node;
    }

    private static void putIfNotNull(ObjectNode node, String field, String value) {
        if (value != null) {
            node.put(field, value);
        }
    }

    // ==================== 读 ====================

    /**
     * 读完整 SlideDeck JSON 或裸 slides 数组（Dify 主路径输出）。
     * slides 整体不可解析/为空时抛 BusinessException，由调用方决定降级。
     */
    public static SlideDeck readDeck(JsonNode root, String themeCode) {
        JsonNode slidesNode = root.isArray() ? root : root.path("slides");
        if (!slidesNode.isArray() || slidesNode.isEmpty()) {
            throw new BusinessException("PPT 内容为空");
        }
        SlideDeck deck = new SlideDeck();
        deck.setSchemaVersion(root.isObject() && root.hasNonNull("schemaVersion")
                ? root.get("schemaVersion").asInt(1) : SlideDeck.CURRENT_SCHEMA_VERSION);
        deck.setThemeCode(themeCode != null ? themeCode
                : root.isObject() ? textOrNull(root, "themeCode") : null);
        List<Slide> slides = new ArrayList<>();
        for (JsonNode slideNode : slidesNode) {
            Slide slide = readSlide(slideNode);
            if (slide != null) {
                slides.add(slide);
            }
        }
        if (slides.isEmpty()) {
            throw new BusinessException("PPT 内容为空");
        }
        deck.setSlides(slides);
        String title = root.isObject() ? textOrNull(root, "title") : null;
        if (title == null || title.isBlank()) {
            title = slides.stream()
                    .filter(s -> s.getLayout() == LayoutType.COVER)
                    .map(Slide::getTitle)
                    .findFirst()
                    .orElse(slides.get(0).getTitle());
        }
        deck.setTitle(title);
        return deck;
    }

    /** 单页读取；title 兜底后仍为空则跳过该页（返回 null） */
    public static Slide readSlide(JsonNode node) {
        if (node == null || !node.isObject()) {
            return null;
        }
        Slide slide = new Slide();
        slide.setLayout(LayoutType.parseOrFallback(textOrNull(node, "layout")));
        String title = textOrNull(node, "title");
        List<Block> blocks = readBlocks(node.path("blocks"));
        if (title == null || title.isBlank()) {
            title = firstBlockText(blocks);
            if (title != null && title.length() > 30) {
                title = title.substring(0, 30);
            }
        }
        if (title == null || title.isBlank()) {
            log.warn("PPT 页标题缺失且无正文可兜底，跳过该页");
            return null;
        }
        slide.setTitle(title.strip());
        slide.setSubtitle(textOrNull(node, "subtitle"));
        slide.setFooter(textOrNull(node, "footer"));
        slide.setNotes(textOrNull(node, "notes"));
        slide.setShowPageNo(node.hasNonNull("showPageNo") && node.get("showPageNo").isBoolean()
                ? node.get("showPageNo").asBoolean() : null);
        slide.setBlocks(blocks);
        if (blocks.isEmpty()) {
            log.warn("PPT 页 [{}] 无正文块，仅保留标题", title);
        }
        return slide;
    }

    private static List<Block> readBlocks(JsonNode blocksNode) {
        List<Block> blocks = new ArrayList<>();
        if (blocksNode == null || !blocksNode.isArray()) {
            return blocks;
        }
        for (JsonNode blockNode : blocksNode) {
            Block block = readBlock(blockNode);
            if (block != null) {
                blocks.add(block);
            }
        }
        return blocks;
    }

    /** 未知 type 转 TextBlock 尽力展示；字段缺失按 3.5 容错 */
    public static Block readBlock(JsonNode node) {
        if (node == null || !node.isObject()) {
            return null;
        }
        String type = textOrNull(node, "type");
        if (type == null) {
            return null;
        }
        switch (type.toLowerCase(java.util.Locale.ROOT)) {
            case "text": {
                String text = textOrNull(node, "text");
                return text == null || text.isBlank() ? null : new Block.TextBlock(text);
            }
            case "bullets": {
                JsonNode itemsNode = node.path("items");
                if (!itemsNode.isArray() || itemsNode.isEmpty()) {
                    return null;
                }
                List<Block.BulletItem> items = new ArrayList<>();
                for (JsonNode itemNode : itemsNode) {
                    String text = itemNode.isTextual() ? itemNode.asText() : textOrNull(itemNode, "text");
                    if (text == null || text.isBlank()) {
                        continue;
                    }
                    int weight = itemNode.isObject() && itemNode.hasNonNull("weight")
                            ? clamp(itemNode.get("weight").asInt(5), 0, 9) : 5;
                    int level = itemNode.isObject() && itemNode.hasNonNull("level")
                            ? clamp(itemNode.get("level").asInt(1), 1, 2) : 1;
                    items.add(new Block.BulletItem(text, weight, level));
                }
                if (items.isEmpty()) {
                    return null;
                }
                if (items.size() > MAX_BULLET_ITEMS) {
                    // 按 weight 降序保留前 6 条（按下标去重，避免同值条目重复保留），再恢复原始相对顺序
                    final List<Block.BulletItem> source = items;
                    List<Integer> indexes = new ArrayList<>();
                    for (int i = 0; i < source.size(); i++) {
                        indexes.add(i);
                    }
                    indexes.sort(Comparator.comparingInt((Integer i) -> source.get(i).weight()).reversed());
                    java.util.Set<Integer> keptIndexes = new java.util.HashSet<>(indexes.subList(0, MAX_BULLET_ITEMS));
                    List<Block.BulletItem> kept = new ArrayList<>();
                    for (int i = 0; i < source.size(); i++) {
                        if (keptIndexes.contains(i)) {
                            kept.add(source.get(i));
                        }
                    }
                    log.debug("要点超过 {} 条，按权重截断: {} -> {}", MAX_BULLET_ITEMS, source.size(), kept.size());
                    items = kept;
                }
                return new Block.BulletBlock(items);
            }
            case "code": {
                JsonNode linesNode = node.path("lines");
                List<String> lines = new ArrayList<>();
                if (linesNode.isArray()) {
                    for (JsonNode line : linesNode) {
                        lines.add(line.asText(""));
                    }
                } else if (linesNode.isTextual()) {
                    // 容错：模型违规压成单个多行字符串时拆开，最坏只损失格式
                    lines.addAll(List.of(linesNode.asText().split("\n", -1)));
                }
                if (lines.isEmpty()) {
                    return null;
                }
                if (lines.size() > MAX_CODE_LINES) {
                    log.warn("代码超过 {} 行，截断: {} 行", MAX_CODE_LINES, lines.size());
                    lines = new ArrayList<>(lines.subList(0, MAX_CODE_LINES - 1));
                    lines.add("// ...");
                }
                return new Block.CodeBlock(textOrNull(node, "lang"), lines, textOrNull(node, "caption"));
            }
            case "table": {
                List<String> headers = readStringArray(node.path("headers"));
                if (headers.isEmpty()) {
                    return null;
                }
                if (headers.size() > MAX_TABLE_COLS) {
                    headers = headers.subList(0, MAX_TABLE_COLS);
                }
                List<List<String>> rows = new ArrayList<>();
                JsonNode rowsNode = node.path("rows");
                if (rowsNode.isArray()) {
                    for (JsonNode rowNode : rowsNode) {
                        // AI 契约的行是 {"cells":[...]} 对象（工作流不支持数组套数组），兼容纯数组写法
                        JsonNode cellsNode = rowNode.isObject() ? rowNode.path("cells") : rowNode;
                        List<String> row = readStringArray(cellsNode);
                        if (row.isEmpty()) {
                            continue;
                        }
                        rows.add(normalizeRow(row, headers.size()));
                    }
                }
                if (rows.size() > MAX_TABLE_ROWS) {
                    log.warn("表格超过 {} 行，截断: {} 行", MAX_TABLE_ROWS, rows.size());
                    rows = new ArrayList<>(rows.subList(0, MAX_TABLE_ROWS - 1));
                    List<String> ellipsis = new ArrayList<>();
                    for (int i = 0; i < headers.size(); i++) {
                        ellipsis.add("…");
                    }
                    rows.add(ellipsis);
                }
                return new Block.TableBlock(headers, rows);
            }
            case "quote": {
                String text = textOrNull(node, "text");
                return text == null || text.isBlank() ? null
                        : new Block.QuoteBlock(text, textOrNull(node, "cite"));
            }
            case "image": {
                String src = textOrNull(node, "src");
                return src == null || src.isBlank() ? null
                        : new Block.ImageBlock(src, textOrNull(node, "alt"), textOrNull(node, "caption"));
            }
            case "formula": {
                String latex = textOrNull(node, "latex");
                return latex == null || latex.isBlank() ? null
                        : new Block.FormulaBlock(latex, textOrNull(node, "fallbackText"));
            }
            default: {
                String text = textOrNull(node, "text");
                if (text == null || text.isBlank()) {
                    log.debug("未知 Block 类型 [{}] 且无 text 字段，忽略", type);
                    return null;
                }
                log.debug("未知 Block 类型 [{}]，转 TextBlock 尽力展示", type);
                return new Block.TextBlock(text);
            }
        }
    }

    private static List<String> normalizeRow(List<String> row, int cols) {
        List<String> normalized = new ArrayList<>(row.subList(0, Math.min(row.size(), cols)));
        while (normalized.size() < cols) {
            normalized.add("");
        }
        return normalized;
    }

    private static List<String> readStringArray(JsonNode node) {
        List<String> values = new ArrayList<>();
        if (node != null && node.isArray()) {
            for (JsonNode item : node) {
                values.add(item.asText(""));
            }
        }
        return values;
    }

    private static String firstBlockText(List<Block> blocks) {
        for (Block block : blocks) {
            switch (block) {
                case Block.TextBlock b -> { return b.text(); }
                case Block.BulletBlock b -> {
                    if (!b.items().isEmpty()) {
                        return b.items().get(0).text();
                    }
                }
                case Block.QuoteBlock b -> { return b.text(); }
                default -> { }
            }
        }
        return null;
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() || !value.isValueNode() ? null : value.asText();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    // ==================== 工具 ====================

    public static JsonNode readTree(String json) {
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            throw new BusinessException("PPT JSON 解析失败: " + e.getMessage());
        }
    }

    /** sha256 前 8 位，预览缓存 key 用 */
    public static String deckHash(String slidesJson) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(slidesJson.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash).substring(0, 8);
        } catch (Exception e) {
            return "00000000";
        }
    }
}