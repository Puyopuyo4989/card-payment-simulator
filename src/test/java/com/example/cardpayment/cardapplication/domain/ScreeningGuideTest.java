package com.example.cardpayment.cardapplication.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * 審査の目安の計算（006 spec FR-004・FR-008a、data-model.md 3、research.md R3）。Spring も DB も使わない。 期待値は spec の表と
 * research.md R3 の文から写した。値はすべて架空のもの。
 */
class ScreeningGuideTest {

    /** spec US1 場面5：年収300万円・ほかの返済2万円。勤続1年以上と0年。 */
    @ParameterizedTest(name = "利用枠{0}万円・勤続{1}年 → {2}")
    @CsvSource({
        "30,  1, GOOD",
        "30,  0, CAUTION",
        "50,  1, GOOD",
        "50,  0, CAUTION",
        "80,  1, CAUTION",
        "80,  0, CAUTION",
        "100, 1, DIFFICULT",
        "100, 0, DIFFICULT",
    })
    void 場面5の表のとおりの段階になる(int limit, int years, ScreeningLevel expected) {
        assertThat(evaluate(300, limit, 20000, years).level()).isEqualTo(expected);
    }

    /** spec US1 場面6：区切りちょうどは、よいほうの段階（勤続1年）。 */
    @ParameterizedTest(name = "年収{0}万円・利用枠{1}万円 → {2}")
    @CsvSource({
        "500, 100, GOOD",
        "500, 101, CAUTION",
        "300, 100, CAUTION",
        "300, 101, DIFFICULT",
    })
    void 区切りちょうどはよいほうの段階になる(int income, int limit, ScreeningLevel expected) {
        assertThat(evaluate(income, limit, 0, 1).level()).isEqualTo(expected);
    }

    /** spec US1 場面7：返済に回せる額が0円以下なら、利用枠・勤続年数に関わらずきびしい。 */
    @ParameterizedTest(name = "年収{0}万円・返済{1}円・利用枠{2}万円・勤続{3}年 → きびしい")
    @CsvSource({
        "0,   0,      1, 10",
        "100, 83334,  1, 10",
        "120, 100000, 1, 10",
    })
    void 返済に回せる額が0円以下ならきびしい(int income, int repayment, int limit, int years) {
        assertThat(evaluate(income, limit, repayment, years).level())
                .isEqualTo(ScreeningLevel.DIFFICULT);
    }

    /** 上限の組み合わせ（spec エッジケース）。桁があふれない。 */
    @ParameterizedTest(name = "年収{0}万円・返済{1}円・利用枠{2}万円・勤続{3}年 → {4}")
    @CsvSource({
        "9999, 0,       999, 0,  CAUTION",
        "9999, 0,       999, 80, GOOD",
        "0,    9999999, 999, 0,  DIFFICULT",
    })
    void 上限の値でも決まりどおりになる(int income, int repayment, int limit, int years, ScreeningLevel expected) {
        assertThat(evaluate(income, limit, repayment, years).level()).isEqualTo(expected);
    }

    @Test
    void 順1の理由の文_マイナス() {
        assertThat(evaluate(100, 1, 100000, 3).reason()).isEqualTo("返済に回せる額（−200,000円）は、0円以下です。");
    }

    @Test
    void 順1の理由の文_0円() {
        assertThat(evaluate(120, 1, 100000, 3).reason()).isEqualTo("返済に回せる額（0円）は、0円以下です。");
    }

    @Test
    void 順2の理由の文() {
        assertThat(evaluate(300, 50, 20000, 3).reason())
                .isEqualTo("希望する利用枠（500,000円）は、返済に回せる額（2,760,000円）の5分の1以下です。");
    }

    @Test
    void 順2で勤続年数により下げたときの理由の文() {
        assertThat(evaluate(300, 50, 20000, 0).reason())
                .isEqualTo(
                        "希望する利用枠（500,000円）は、返済に回せる額（2,760,000円）の5分の1以下ですが、"
                                + "勤続年数（0年）が1年未満のため、1段階下げました。");
    }

    @Test
    void 順3の理由の文() {
        assertThat(evaluate(300, 80, 20000, 3).reason())
                .isEqualTo("希望する利用枠（800,000円）は、返済に回せる額（2,760,000円）の5分の1を超え、3分の1以下です。");
    }

    @Test
    void 順4の理由の文() {
        assertThat(evaluate(300, 100, 20000, 3).reason())
                .isEqualTo("希望する利用枠（1,000,000円）は、返済に回せる額（2,760,000円）の3分の1を超えます。");
    }

    /** spec FR-008a・SC-004：勤続年数だけが違っても、きびしいに入るかどうかは変わらない。 */
    @ParameterizedTest(name = "年収{0}万円・返済{1}円・利用枠{2}万円")
    @CsvSource({
        "300,  20000,   30",
        "300,  20000,   50",
        "300,  20000,   80",
        "300,  20000,   100",
        "500,  0,       100",
        "500,  0,       101",
        "300,  0,       100",
        "300,  0,       101",
        "0,    0,       1",
        "100,  83334,   1",
        "120,  100000,  1",
        "9999, 0,       999",
        "0,    9999999, 999",
    })
    void 勤続年数だけではきびしいかどうかが変わらない(int income, int repayment, int limit) {
        boolean difficultAt0 =
                evaluate(income, limit, repayment, 0).level() == ScreeningLevel.DIFFICULT;
        boolean difficultAt1 =
                evaluate(income, limit, repayment, 1).level() == ScreeningLevel.DIFFICULT;
        assertThat(difficultAt0).isEqualTo(difficultAt1);
    }

    private static ScreeningGuide evaluate(int income, int limit, int repayment, int years) {
        return ScreeningGuide.evaluate(
                BigDecimal.valueOf(income),
                BigDecimal.valueOf(limit),
                BigDecimal.valueOf(repayment),
                years);
    }
}
