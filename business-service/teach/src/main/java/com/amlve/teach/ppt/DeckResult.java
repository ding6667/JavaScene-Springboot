package com.amlve.teach.ppt;

import com.amlve.teach.ppt.model.SlideDeck;

/** deck 可空；render 永不为 null（NO_CONTENT 时为 RenderResult.noContent()） */
public record DeckResult(SlideDeck deck, RenderResult render) {}