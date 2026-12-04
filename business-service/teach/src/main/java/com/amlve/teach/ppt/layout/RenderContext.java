package com.amlve.teach.ppt.layout;

/**
 * 渲染上下文：只有稿件级信息。禁止提供页码/总页数——
 * 拆页发生在版式层，页码只能在全部页 flatten 后由 PageDecorator 统一填。
 */
public record RenderContext(String deckTitle, int slideIndex) {}
