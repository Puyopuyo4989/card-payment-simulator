# 0020 エラーの返事（Problem Details）に instance を付けない

## 状態

Accepted（2026-12-15 にユーザーが決めた）

## 背景

- API のエラーは RFC 9457（Problem Details）の形で返している。これまでは `instance` に、呼ばれたパス（例：`/api/card-applications`）が入っていた。
  - コントローラーのエラー（400・404・409）は、Spring が自動で付けていた。
  - Spring Security のフィルターで返すエラー（401・403、ログインの 400・401）は、自分たちの部品（`ProblemWriter`）で付けていた。
- Spring Framework 7.1（Spring Boot 4.2）で、Spring は `instance` を付けなくなった（spring-framework の issue #35969。7.1.0-RC1 で変更）。
  理由は、RFC 9457 の `instance` は「その1回のエラーを見分ける URI」であり、呼ばれたパスを入れるのは RFC と合わないため。設定で元に戻す方法はない。
- 001〜004 の contracts は `instance` を「呼ばれたパス。Spring が付ける」と書いていた。このアプリのために要る項目として決めたものではない。
- 画面（`frontend/`）と E2E テストは、`instance` を使っていない（2026-12-15 に検索して確かめた）。

## 決定

- エラーの返事に `instance` を付けない。コントローラーのエラーも、Spring Security のフィルターで返すエラーも、同じ形にそろえる。
- 001〜004 の contracts から `instance` を外す（API の約束の変更）。
- Spring Boot 4.1 のままでも 4.2 に上げても通るように、先に次の形にする。
  - `ProblemWriter` から `instance` を外す。
  - テストは `instance` を確かめない（4.1 では Spring が付けるので、「ない」ことはまだ確かめられない）。
- Spring Boot 4.2 に上げたあと、テストに「`instance` がない」ことを確かめる形を足す。
  - 【2026-12-16 に済んだ】Spring Boot 4.2 に上げた（PR #70）あと、コントローラーのエラー（400・404・409）のテストに「`instance` がない」ことを確かめる形を足した。
    わざと `instance` を付けると、足したテストが落ちることを確かめた。

## 検討した他の案

| 案 | 内容 | 採らなかった理由 |
|---|---|---|
| 今までどおり `instance` に呼ばれたパスを入れる | `ApiExceptionHandler` で `instance` を入れ、contracts とテストは変えない | RFC と合わない形を、自分たちで持ち続けることになる。`instance` を使っている画面はない |
| **`instance` を付けない（採用）** | Spring 7.1 と RFC 9457 に合わせる | ― |

## 結果

### 良い影響

- Spring と RFC 9457 に合う。Spring の版を上げても、エラーの形が変わらない。
- エラーによって `instance` があったりなかったりすることがない。

### 悪い影響

- API の約束が変わる。`instance` を読んでいる使い手がいたら壊れる（今は画面も E2E も使っていない）。
- Spring Boot 4.1 の間は、コントローラーのエラー（400・404・409）に、Spring が `instance` を付けたままになっていた。その間は、contracts と実際の返事が少しちがっていた。
  【2026-12-16】Spring Boot 4.2 に上げ（PR #70）、このずれはなくなった。今は、Problem Details の形で返すエラー（400・401・403・404・409）には `instance` を付けないことを、テストで確かめている。
  405 のように Spring が自分で作るエラーは、Problem Details の形ではないため、確かめていない。
