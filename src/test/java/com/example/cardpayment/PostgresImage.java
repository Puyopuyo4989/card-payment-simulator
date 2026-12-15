package com.example.cardpayment;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

/**
 * テストで使う PostgreSQL のイメージを compose.yaml から読む（ADR 0019）。
 *
 * <p>版を書く場所を compose.yaml にまとめ、Dependabot が compose.yaml を上げればテストも同じ版になるようにする。 compose.prod.yaml
 * と同じ版であることは PostgresImageTests で確かめる。
 */
final class PostgresImage {

    // e2e/scripts/run.sh にも同じ読み方（sed）がある。書き方の決まりを変えるときは、両方を直す
    private static final Pattern IMAGE_LINE =
            Pattern.compile(
                    "^\\s*image:\\s*[\"']?(postgres:[^\\s\"']+)[\"']?\\s*$", Pattern.MULTILINE);

    private PostgresImage() {}

    /** リポジトリのルートの compose.yaml から読む。テストは Maven がリポジトリのルートで動かす。 */
    static String fromCompose() {
        return read(Path.of("compose.yaml"));
    }

    static String read(Path composeFile) {
        try {
            return parse(Files.readString(composeFile));
        } catch (IOException e) {
            throw new UncheckedIOException(composeFile.toAbsolutePath() + " を読めない", e);
        }
    }

    static String parse(String composeText) {
        List<String> images =
                IMAGE_LINE.matcher(composeText).results().map(m -> m.group(1)).toList();
        if (images.size() != 1) {
            throw new IllegalStateException(
                    "compose の postgres のイメージは1つだけのはずが " + images.size() + " 個ある: " + images);
        }
        return images.get(0);
    }
}
