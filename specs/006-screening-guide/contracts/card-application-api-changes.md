# API契約の変更：審査の目安

**状態**: 採用（2026-12-17）。research.md の R2 案B・R3 案A に、ユーザーが決めた。
**もとの契約**: [003 の card-application-api.md](../../003-card-application/contracts/card-application-api.md)。ここに書いていないものは変えない。
**項目の意味**: [data-model.md](../data-model.md)。

- ログインが要る。ログインしていないときは 401（[004 の auth-api.md](../../004-staff-auth/contracts/auth-api.md)「共通」）。spec FR-010。
- エラーの形は 003 と同じ（RFC 9457 ＋ `errors[]`、`instance` を付けない。ADR 0020）。
- 例の値は、すべて架空のもの（spec FR-012）。

---

## 1. 申込を登録する（003 contracts 1 の変更）

```text
POST /api/card-applications
```

### リクエストに足す項目

今の6項目と同じく、入力されたままの文字列で受ける。3つとも必須。

```json
{
  "nameKanji": "テスト 太郎",
  "nameKana": "テスト　タロウ",
  "birthDate": "1990-04-01",
  "annualIncome": "300",
  "desiredCreditLimit": "80",
  "otherMonthlyRepayment": "20000",
  "yearsOfService": "3",
  "employerName": "テスト株式会社",
  "phoneNumber": "0000000000"
}
```

| 項目 | 単位 | 範囲 |
|---|---|---|
| `desiredCreditLimit` | 万円 | 1〜999 の整数 |
| `otherMonthlyRepayment` | 円 | 0〜9,999,999 の整数 |
| `yearsOfService` | 年 | 0〜80 の整数 |

### メッセージの一覧に足すもの

research.md R6 の表のとおり。項目ごとに「必須 → 形式 → 範囲」の順で、最初に当てはまった1つを返す（003 と同じ）。

### レスポンス：成功（201 Created）

詳細（下の2）と同じ形。

---

## 2. 申込の詳細（003 contracts 3 の変更）

```text
GET /api/card-applications/{applicationNumber}
```

### レスポンスに足す項目

3項目を足す。この機能より前に登録された申込は、3つとも `null`。
状態の変更（003 contracts 4）・差し戻し（003 contracts 7）の成功の返事も、同じ形なので3項目が付く。目安は付かない。

```json
{
  "applicationNumber": "A00000001",
  "annualIncome": 300,
  "desiredCreditLimit": 80,
  "otherMonthlyRepayment": 20000,
  "yearsOfService": 3,
  "…": "ほかの項目は 003 contracts 3 のまま"
}
```

金額（`desiredCreditLimit`・`otherMonthlyRepayment`）は、年収と同じく整数の number で返す。

---

## 3. 審査の目安（新しく足す。research.md R2 案B）

```text
GET /api/card-applications/{applicationNumber}/screening-guide
```

パラメーターはない。状態・変更履歴は変えない（spec FR-005）。どの状態の申込でも返す（spec FR-006）。

### レスポンス：成功（200 OK）

```json
{
  "level": "CAUTION",
  "reason": "希望する利用枠（800,000円）は、返済に回せる額（2,760,000円）の5分の1を超え、3分の1以下です。"
}
```

| `level` | 画面の名前 |
|---|---|
| `GOOD` | よさそう |
| `CAUTION` | 要注意 |
| `DIFFICULT` | きびしい |
| `NOT_AVAILABLE` | （段階を出さない。3項目が未登録の申込） |

`reason` の文は research.md R3 の表のとおり。

3項目が未登録の申込：

```json
{
  "level": "NOT_AVAILABLE",
  "reason": "目安に使う項目（希望する利用枠・ほかの借入の毎月の返済額・勤続年数）が登録されていないため、目安を出せません。"
}
```

### レスポンス：見つからない（404）

詳細（003 contracts 3）の 404 と同じ形。

### レスポンス：ログインしていない（401）

004 の auth-api.md「共通」と同じ。目安も返さない（spec FR-010）。

---

## 4. 変えないもの

- 一覧（003 contracts 2・6、005 の `mine`）と件数（005 contracts 1）は変えない。目安を一覧に出さない（spec FR-011）。
- 状態の変更・差し戻しのリクエストと確かめる順番は変えない。目安によって止めない（spec FR-005）。
