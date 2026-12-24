// わざと途中を壊したファイル（tools/semgrep/test.sh で使う。ADR 0018）。
// Semgrep は読めたところだけを調べ、壊れたところの float を見つけない。--strict がないと、終了コード 0 で通ってしまう。
package com.example;

public class PartlyBroken {
    long price = 1;
    }}}} ((( void m( { float f = 2;
    @@@ ###
