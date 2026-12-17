-- 審査の目安に使う3項目（specs/006-screening-guide/spec.md FR-002、data-model.md 1、research.md R4）。
-- 申込の表に、希望する利用枠・ほかの借入の毎月の返済額・勤続年数の3列を足す。
-- この機能より前に登録された申込は、3列とも NULL のまま残す（あとから入れる手段は作らない。003 FR-006）。
-- この機能のあとに登録する申込は、登録のときに3項目が必須なので、3列とも値がある。
-- 値の制約は、コードの誤りで変な値が入るのを止める最後の守り（V2 と同じ考え方。入力のチェックはアプリが正）。
-- このファイルは、main に入ってデプロイしたら書き換えない。直すときは V6 を足す（ADR 0011）。

ALTER TABLE card_application
    -- 希望する利用枠（万円）。金額なので numeric で持つ（constitution 原則III）。NULL はこの機能より前の申込
    ADD COLUMN desired_credit_limit numeric(3, 0)
        CONSTRAINT card_application_desired_credit_limit_check CHECK (desired_credit_limit BETWEEN 1 AND 999),
    -- ほかの借入の毎月の返済額（円）。借入がないときは0。金額なので numeric。NULL はこの機能より前の申込
    ADD COLUMN other_monthly_repayment numeric(7, 0)
        CONSTRAINT card_application_other_monthly_repayment_check CHECK (other_monthly_repayment BETWEEN 0 AND 9999999),
    -- 勤続年数（年）。1年未満は0。金額ではないので整数の型。NULL はこの機能より前の申込
    ADD COLUMN years_of_service smallint
        CONSTRAINT card_application_years_of_service_check CHECK (years_of_service BETWEEN 0 AND 80);

-- 3列とも NULL か、3列とも NULL でない。1列だけ入った行をコードの誤りで作らないようにする。
-- 既存の行は3列とも NULL で足されるので、この制約に違反する行はない
ALTER TABLE card_application
    ADD CONSTRAINT card_application_screening_guide_fields_check CHECK (
        (desired_credit_limit IS NULL AND other_monthly_repayment IS NULL AND years_of_service IS NULL)
        OR (desired_credit_limit IS NOT NULL AND other_monthly_repayment IS NOT NULL AND years_of_service IS NOT NULL));
