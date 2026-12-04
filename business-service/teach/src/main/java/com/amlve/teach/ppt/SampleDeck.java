package com.amlve.teach.ppt;

import com.amlve.teach.ppt.model.Block;
import com.amlve.teach.ppt.model.LayoutType;
import com.amlve.teach.ppt.model.Slide;
import com.amlve.teach.ppt.model.SlideDeck;

import java.util.List;

/**
 * 主题选择器示例稿件（固定 2 页：封面 + 代码演示）。
 * 主题详情接口按所选主题渲染成 samplePages，前端不得内置 DrawOp 样例或按 token 改色。
 */
public final class SampleDeck {

    private SampleDeck() {
    }

    public static SlideDeck create(String themeCode) {
        SlideDeck deck = new SlideDeck();
        deck.setSchemaVersion(SlideDeck.CURRENT_SCHEMA_VERSION);
        deck.setTitle("主题效果示例");
        deck.setThemeCode(themeCode);

        Slide cover = new Slide();
        cover.setLayout(LayoutType.COVER);
        cover.setTitle("Java 程序设计");
        cover.setSubtitle("主题效果示例");
        cover.setFooter("智教 JavaScene");
        cover.setShowPageNo(false);

        Slide code = new Slide();
        code.setLayout(LayoutType.CODE);
        code.setTitle("代码演示");
        code.setSubtitle("一个最简单的 Hello World");
        code.setBlocks(List.of(
                new Block.CodeBlock("java", List.of(
                        "public class Hello {",
                        "    public static void main(String[] args) {",
                        "        System.out.println(\"Hello, JavaScene!\");",
                        "    }",
                        "}"), "Hello.java"),
                new Block.BulletBlock(List.of(
                        new Block.BulletItem("第1行：`public class` 声明公开类", 9, 1),
                        new Block.BulletItem("第3行：输出语句是程序的入口行为", 8, 1)))));
        code.setFooter("P.1");

        deck.setSlides(List.of(cover, code));
        return deck;
    }
}