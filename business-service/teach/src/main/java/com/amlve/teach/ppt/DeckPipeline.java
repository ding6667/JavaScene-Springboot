package com.amlve.teach.ppt;

import com.amlve.teach.ppt.model.SlideDeck;

/**
 * PPT 生成门面：parse / render / build，供异步生成与下载补生成两处调用点复用。
 * build 不抛业务异常；内部异常转 RENDER_FAILED / NO_CONTENT 并记 error。
 */
public interface DeckPipeline {

    /** 只解析，不落盘；slidesJson 为空/解析失败返回 null */
    SlideDeck parse(String slidesJson, String themeCode);

    /** 只渲染已解析的 deck；不写 DB */
    RenderResult render(SlideDeck deck, String themeCode);

    /** parse + render 的组合，供异步生成使用；不抛业务异常 */
    DeckResult build(String slidesJson, String themeCode);
}
