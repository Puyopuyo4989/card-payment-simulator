// 金額の決まり（money.yml）のテスト。semgrep --test で動かす（tools/semgrep/test.sh）。
// 「ruleid:」の次の行は、見つけなければならない。「ok:」の次の行は、見つけてはいけない。
// このファイルはコンパイルしない（src の外に置いている）。
package money;

import static java.util.stream.Collectors.averagingLong;

import java.math.BigDecimal;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.function.BiFunction;
import java.util.function.DoubleSupplier;
import java.util.function.DoubleToLongFunction;
import java.util.function.DoubleUnaryOperator;
import java.util.function.LongToDoubleFunction;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.DoubleStream;
import java.util.stream.LongStream;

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

    // 中身のないメソッドの宣言（インターフェース。Spring Data の repository など）
    interface RateRepository {
        // ruleid: money-no-floating-point
        double rate();

        // ruleid: money-no-floating-point
        Double sumAmount();

        // ruleid: money-no-floating-point
        long withParameter(long yen, double ratio);

        // ruleid: money-no-floating-point
        List<Double> all();

        // ruleid: money-no-floating-point
        Map<String, Double> byPlan();

        // ruleid: money-no-floating-point
        Map<Float, String> byRatio();

        // ruleid: money-no-floating-point
        long withListParameter(List<Double> ratios);

        // ruleid: money-no-floating-point
        long withMapParameter(Map<String, Float> ratios);

        // ruleid: money-no-floating-point
        long withMapKeyParameter(Map<Double, String> ratios);
    }

    // 型の引数を持つ配列
    // ruleid: money-no-floating-point
    private Map<String, Double>[] ratesArray;

    // ruleid: money-no-floating-point
    private List<Float>[] ratioArray;

    // ? extends・? super
    // ruleid: money-no-floating-point
    private List<? extends Double> upperBounded;

    // ruleid: money-no-floating-point
    long withWildcardParameter(List<? super Float> ratios) {
        return 0;
    }

    // クラスの型の変数の上限
    // ruleid: money-no-floating-point
    static class Holder<T extends Float> {}

    // instanceof と switch の型のパターン
    long typePatterns(Object value) {
        // ruleid: money-no-floating-point
        if (value instanceof Double d) {
            return 0;
        }
        // ruleid: money-no-floating-point
        if (value instanceof Float) {
            return 0;
        }
        // switch は、switch の行を指す
        // ruleid: money-no-floating-point
        long arrow = switch (value) {
            case String s -> 2;
            case Double d -> 1;
            default -> 0;
        };
        // ruleid: money-no-floating-point
        switch (value) {
            case String s:
                return 2;
            case Float f:
                return 1;
            default:
                return arrow;
        }
    }

    // 型を書いたラムダの引数
    long typedLambda() {
        // ruleid: money-no-floating-point
        DoubleToLongFunction f = (double d) -> 0L;
        // ruleid: money-no-floating-point
        BiFunction<Long, Float, Long> g = (Long yen, Float ratio) -> yen;
        return 0;
    }

    // 引数の数を決めない書き方（double... xs）
    // ruleid: money-no-floating-point
    long sum(double... xs) {
        return 0;
    }

    // ruleid: money-no-floating-point
    long sumBoxed(long yen, Double... xs) {
        return yen;
    }

    interface VarargsRepository {
        // ruleid: money-no-floating-point
        long sum(Float... xs);
    }

    // コンストラクタの引数（中で使っていないものも）
    static class Fee {
        private final BigDecimal rate;

        // ruleid: money-no-floating-point
        Fee(long yen, Double ratio) {
            this.rate = BigDecimal.ONE;
        }

        // ruleid: money-no-floating-point
        Fee(List<Float> ratios) {
            this.rate = BigDecimal.ONE;
        }

        // ruleid: money-no-floating-point
        Fee(String plan, double... ratios) {
            this.rate = BigDecimal.ONE;
        }
    }

    // Java にもとからある、小数用の型（名前が Double・Float だけではないもの）
    // ruleid: money-no-floating-point
    private DoubleStream stream;

    // ruleid: money-no-floating-point
    private OptionalDouble optional;

    // ruleid: money-no-floating-point
    private ToDoubleFunction<BigDecimal> toDouble;

    // ruleid: money-no-floating-point
    private DoubleSupplier supplier;

    // ruleid: money-no-floating-point
    private DoubleSummaryStatistics stats;

    // ruleid: money-no-floating-point
    private DoubleUnaryOperator operator;

    // ruleid: money-no-floating-point
    private LongToDoubleFunction longToDouble;

    // ruleid: money-no-floating-point
    private DoubleAdder adder;

    // ruleid: money-no-floating-point
    private List<OptionalDouble> optionals;

    interface StatsRepository {
        // ruleid: money-no-floating-point
        OptionalDouble averageAmount();
    }

    long streamOfDouble(List<Long> amounts) {
        // ruleid: money-no-floating-point
        return Math.round(amounts.stream().mapToDouble(a -> a).sum());
    }

    long asDoubleStream(List<Long> amounts) {
        // ruleid: money-no-floating-point
        return amounts.stream().mapToLong(a -> a).asDoubleStream().count();
    }

    long staticCall() {
        // ruleid: money-no-floating-point
        return DoubleStream.of(1, 2).count();
    }

    // Collectors の、小数を返す集計（平均、小数の合計、小数の集計）
    long collectors(List<Long> amounts) {
        // ruleid: money-no-floating-point
        long a = Math.round(amounts.stream().collect(Collectors.averagingLong(x -> x)));
        // ruleid: money-no-floating-point
        long b = Math.round(amounts.stream().collect(Collectors.averagingInt(Long::intValue)));
        // ruleid: money-no-floating-point
        long c = Math.round(amounts.stream().collect(Collectors.averagingDouble(x -> x)));
        // ruleid: money-no-floating-point
        long d = Math.round(amounts.stream().collect(Collectors.summingDouble(x -> x)));
        // ruleid: money-no-floating-point
        long e = amounts.stream().collect(Collectors.summarizingDouble(x -> x)).getCount();
        // static import で呼ぶもの
        // ruleid: money-no-floating-point
        long f = Math.round(amounts.stream().collect(averagingLong(x -> x)));
        return a + b + c + d + e + f;
    }

    // ---- 見つけてはいけないもの ----

    // Collectors の、整数を返す集計
    long integerCollectors(List<Long> amounts) {
        // ok: money-no-floating-point
        long a = amounts.stream().collect(Collectors.summingLong(x -> x));
        // ok: money-no-floating-point
        long b = amounts.stream().collect(Collectors.summarizingLong(x -> x)).getSum();
        // ok: money-no-floating-point
        long c = amounts.stream().collect(Collectors.counting());
        return a + b + c;
    }

    // 整数用の型（LongStream など）
    // ok: money-no-floating-point
    private LongStream longStream;

    long integerStream(List<Long> amounts) {
        // ok: money-no-floating-point
        return amounts.stream().mapToLong(a -> a).sum();
    }

    // コンストラクタの引数が整数と BigDecimal だけ
    static class Plain {
        // ok: money-no-floating-point
        Plain(long yen, BigDecimal value, List<Long> amounts) {}
    }

    // 名前が Double・Float で始まるだけの型（複式簿記の仕訳など）
    // ok: money-no-floating-point
    private DoubleEntryJournal journal;

    // ok: money-no-floating-point
    private List<DoubleEntryJournal> journals;

    // ok: money-no-floating-point
    FloatingRatePlan plan(Map<String, DoubleEntryJournal> journals) {
        return null;
    }

    // ok: money-no-floating-point
    long isJournal(Object value) {
        // ok: money-no-floating-point
        return value instanceof DoubleEntryJournal ? 1 : 0;
    }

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
