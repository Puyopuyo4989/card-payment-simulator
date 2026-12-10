// 金額の決まり（money.yml）のテスト。semgrep --test で動かす（tools/semgrep/test.sh）。
// 「ruleid:」の次の行は、見つけなければならない。「ok:」の次の行は、見つけてはいけない。
// このファイルはコンパイルしない（src の外に置いている）。
package money;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

class MoneyRuleExamples {

    // ---- 見つけなければならないもの ----

    // ruleid: money-no-floating-point
    private double rate;

    // ruleid: money-no-floating-point
    private Double boxedRate;

    // ruleid: money-no-floating-point
    private final List<Double> rates = List.of();

    // ruleid: money-no-floating-point
    private final Map<String, Float> ratesByPlan = Map.of();

    // ruleid: money-no-floating-point
    List<Double> rateList() {
        return List.of();
    }

    // ruleid: money-no-floating-point
    long withListParameter(List<Float> ratios) {
        return 0;
    }

    // ruleid: money-no-floating-point
    double[] schedule() {
        // ruleid: money-no-floating-point
        return new double[] {1};
    }

    // ruleid: money-no-floating-point
    float fee() {
        return 0;
    }

    // ruleid: money-no-floating-point
    long withParameter(long yen, double ratio) {
        return yen;
    }

    long localVariables(long yen) {
        // ruleid: money-no-floating-point
        float f = 1;
        // ruleid: money-no-floating-point
        var r = 0.15;
        return yen;
    }

    long decimalLiteralInExpression(long yen) {
        // ruleid: money-no-floating-point
        return Math.round(yen * 0.1);
    }

    long castToFloatingPoint(long yen) {
        // ruleid: money-no-floating-point
        return (long) ((double) yen);
    }

    long power(long yen) {
        // ruleid: money-no-floating-point
        return (long) Math.pow(yen, 2);
    }

    long toFloatingPoint(BigDecimal amount) {
        // ruleid: money-no-floating-point
        return (long) amount.doubleValue();
    }

    long toFloat(BigDecimal amount) {
        // ruleid: money-no-floating-point
        return (long) amount.floatValue();
    }

    BigDecimal fromDecimalLiteral() {
        // ruleid: money-no-floating-point
        return new BigDecimal(0.1);
    }

    BigDecimal valueOfDecimalLiteral() {
        // ruleid: money-no-floating-point
        return BigDecimal.valueOf(1.5);
    }

    // ruleid: money-no-floating-point
    record Rate(long yen, double ratio) {}

    // ruleid: money-no-floating-point
    record Rates(List<Double> values) {}

    // ---- 見つけてはいけないもの ----

    // ok: money-no-floating-point
    record Amount(long yen, BigDecimal value) {}

    // ok: money-no-floating-point
    // double と float と書いただけのコメント
    BigDecimal comment(long yen) {
        // ok: money-no-floating-point
        return BigDecimal.valueOf(yen);
    }

    // ok: money-no-floating-point
    String note = "double と float の話";

    BigDecimal fromString() {
        // ok: money-no-floating-point
        return new BigDecimal("0.1");
    }

    long integerOnly(long yen, int count) {
        // ok: money-no-floating-point
        long doubleCount = yen * 2 / count;
        // ok: money-no-floating-point
        return doubleCount;
    }

    BigDecimal multiply(BigDecimal amount) {
        // ok: money-no-floating-point
        return amount.multiply(new BigDecimal("1.1"));
    }
}
