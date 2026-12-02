-- 承認・否決のあとの差し戻し（spec FR-027〜FR-032、ADR 0013、data-model.md 8.1、research.md R19）。
-- 変更履歴の表に、差し戻しの理由の列と、その制約を足す。
-- V2 の「否決の理由は否決の行だけ」の制約は変えない。差し戻しの行は to_status = 'UNDER_REVIEW' なので、rejection_reason は NULL になる。
-- 遷移（どこからどこへ）は今までどおり DB に書かない（research.md R3）。ここでは「理由がある行の形」だけを守る。
-- このファイルは、main に入ってデプロイしたら書き換えない。直すときは V4 を足す（ADR 0011）。

-- 差し戻しの理由。差し戻しの行（承認・否決 → 審査中）だけにあり、ほかの行は NULL（spec FR-027・FR-028）
ALTER TABLE card_application_status_history
    ADD COLUMN correction_reason varchar(500);

-- 差し戻しの行には理由が必ずあり、差し戻しでない行には理由がない。
-- 既存の行には差し戻しの行がなく、correction_reason は NULL で足されるので、この制約に違反する行はない（research.md R19）
-- 後で V4 から名前で外したり変えたりできるよう、名前を付ける（2026-12-02 の PR 前の確認での指摘。main に入る前に直した）
ALTER TABLE card_application_status_history
    ADD CONSTRAINT status_history_correction_reason_check CHECK (((from_status IN ('APPROVED', 'REJECTED')) AND to_status = 'UNDER_REVIEW')
               = (correction_reason IS NOT NULL));
