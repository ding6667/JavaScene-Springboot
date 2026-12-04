package com.amlve.teach.ppt.parse;

import com.amlve.common.exception.BusinessException;
import com.amlve.teach.ppt.model.DeckCodec;
import com.amlve.teach.ppt.model.SlideDeck;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 主路径解析：Dify slides 数组（或完整 SlideDeck JSON）→ SlideDeck。
 * 字段级容错全部在 DeckCodec 读取层执行；Block 与版式是否匹配不在解析层判断，
 * 统一交给 BlockNormalizer，保证同一份 IR 可被任意版式安全消费。
 */
@Component
public class ModelDeckParser {

    public SlideDeck parse(String slidesJson, String themeCode) {
        if (!StringUtils.hasText(slidesJson)) {
            throw new BusinessException("PPT 内容为空");
        }
        JsonNode root = DeckCodec.readTree(slidesJson);
        return DeckCodec.readDeck(root, themeCode);
    }
}
