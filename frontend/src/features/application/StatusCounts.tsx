import { STATUS_LABELS } from './statusLabels'
import type { StatusCount } from './types'

/** 件数の表示の状態。読み込みは親（一覧）が行い、ここは見せるだけ（005 research.md R7） */
export type CountsState =
  | { kind: 'loading' }
  | { kind: 'success'; counts: StatusCount[] }
  | { kind: 'failed' }

const HEADING_ID = 'status-counts-heading'
const numberFormat = new Intl.NumberFormat('ja-JP')

/**
 * すべての申込の、状態ごとの件数（005 spec FR-001〜FR-006）。
 * 1つの項目に状態の名前と件数を続けて書き、読み上げでも組で伝わるようにする（FR-005）。
 * 押せる部品にはしない（FR-003）ので、Tab キーで止まらない。色は使わず、既存の変数だけで見た目を付ける
 */
export default function StatusCounts({ state }: { state: CountsState }) {
  return (
    <section className="status-counts" aria-labelledby={HEADING_ID}>
      <h2 id={HEADING_ID}>すべての申込の状態</h2>
      {state.kind === 'loading' && <p>件数を読み込んでいます</p>}
      {/* 失敗は読み上げで知らせる。一覧の表示を妨げないよう、alert ではなく polite にする（005 spec FR-006）。
          role="status" にしないのは、一覧の「読み込み中です」（role="status"）とテストで見分けられなくなるため */}
      {state.kind === 'failed' && (
        <p aria-live="polite">件数を表示できませんでした</p>
      )}
      {state.kind === 'success' && (
        <ul aria-labelledby={HEADING_ID}>
          {state.counts.map(({ status, count }) => (
            // 1つの文字列にして出す。分けて書くと、アクセシビリティのツリーで「審査中」「 」「2」「件」に分かれ、
            // 読み上げソフトによっては区切って読まれる（005 tasks T026・T029）
            <li key={status}>
              {`${STATUS_LABELS[status]} ${numberFormat.format(count)}件`}
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
