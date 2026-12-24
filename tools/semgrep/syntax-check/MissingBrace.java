// わざと閉じかっこを足りなくしたファイル（tools/semgrep/test.sh で使う。ADR 0018）。
// Semgrep はこのファイルを読めない。--strict がないと、double を見つけずに終了コード 0 で通ってしまう。
package com.example;

public class MissingBrace {
    void m() {
        double d = 0;
