// .semgrepignore の確かめ（tools/semgrep/test.sh）。Semgrep がもとから見ない名前のフォルダに置いたわな。
// このファイルを見つけなければ、アプリのコードの確認（run.sh）がフォルダごと見逃している。
package com.example.vendor;

class Trap {
    private double rate;
}
