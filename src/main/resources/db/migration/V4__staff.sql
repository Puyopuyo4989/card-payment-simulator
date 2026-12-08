-- 申込管理の担当者のログイン（004 spec FR-012・FR-014・FR-018・FR-020、research.md R2・R3、data-model.md 1）。
-- 担当者の表を作り、状態の変更履歴に、操作した担当者の ID の列を足す。
-- 既存の履歴の行は書き換えない（staff_id は NULL で足され、staff_name は自己申告の名前のまま残る。spec FR-020）。
-- このファイルは、main に入ってデプロイしたら書き換えない。直すときは V5 を足す（ADR 0011）。

-- 担当者。行を作るのは、起動のときの最初の担当者だけ（spec FR-014）。パスワードそのものは持たない（spec FR-012）
CREATE TABLE staff (
    id            bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- ログインID。大文字・小文字を区別する（spec FR-015）
    login_id      varchar(50)  NOT NULL UNIQUE
                  CONSTRAINT staff_login_id_check CHECK (login_id ~ '^[A-Za-z0-9._-]{1,50}$'),
    -- 担当者名。前後の空白を取り除いた値（spec FR-015）
    staff_name    varchar(50)  NOT NULL
                  CONSTRAINT staff_staff_name_check CHECK (length(staff_name) BETWEEN 1 AND 50),
    -- {bcrypt} ＋ BCrypt のハッシュ（68文字。方式を変えるときの余裕を見て100。research.md R4）
    password_hash varchar(100) NOT NULL,
    created_at    timestamptz  NOT NULL
);

-- 操作した担当者（research.md R2 案A）。この機能の前の行は NULL。
-- ON DELETE を指定しないので、変更履歴がある担当者の行は消せない（research.md R3）。担当者ごとに履歴を探す画面はないので、索引は作らない
ALTER TABLE card_application_status_history
    ADD COLUMN staff_id bigint REFERENCES staff (id);
