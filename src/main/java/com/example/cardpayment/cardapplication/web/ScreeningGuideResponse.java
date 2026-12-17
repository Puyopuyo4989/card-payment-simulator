package com.example.cardpayment.cardapplication.web;

import com.example.cardpayment.cardapplication.domain.ScreeningGuide;
import com.example.cardpayment.cardapplication.domain.ScreeningLevel;

/**
 * 審査の目安（006 contracts 3）。段階と理由の文の2つだけを返す。点数・割合・計算の途中の値は返さない（006 spec FR-004）。
 *
 * @param level 段階（GOOD・CAUTION・DIFFICULT・NOT_AVAILABLE）
 * @param reason 理由の文
 */
public record ScreeningGuideResponse(ScreeningLevel level, String reason) {

    static ScreeningGuideResponse from(ScreeningGuide guide) {
        return new ScreeningGuideResponse(guide.level(), guide.reason());
    }
}
