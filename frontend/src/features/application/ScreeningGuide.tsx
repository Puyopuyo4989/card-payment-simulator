import type { ScreeningGuide as Guide, ScreeningLevel } from './types'

/** 目安の表示の状態。読み込みは親（詳細）が行い、ここは見せるだけ（006 research.md R7） */
export type GuideState =
  { kind: 'loading' } | { kind: 'success'; guide: Guide } | { kind: 'failed' }

const HEADING_ID = 'screening-guide-heading'

/** 段階の名前。NOT_AVAILABLE は名前を出さず、理由の文だけを出す（006 research.md R3） */
const LEVEL_LABELS: Record<Exclude<ScreeningLevel, 'NOT_AVAILABLE'>, string> = {
  GOOD: 'よさそう',
  CAUTION: '要注意',
  DIFFICULT: 'きびしい',
}

/**
 * 審査の目安（006 spec FR-001〜FR-005・FR-009）。
 * 段階は色で分けない。どの段階でも同じ要素・同じ class で出し、文字だけで伝える（FR-009）。
 * 押せる部品は置かない。目安から状態を変える操作は出さない（FR-005）
 */
export default function ScreeningGuide({ state }: { state: GuideState }) {
  return (
    <section className="screening-guide" aria-labelledby={HEADING_ID}>
      {/* 詳細の画面のほかの区切り（変更履歴・状態の変更）と同じ高さの見出しにする */}
      <h3 id={HEADING_ID}>審査の目安</h3>
      {state.kind === 'loading' && <p>審査の目安を読み込み中です</p>}
      {/* 失敗は読み上げで知らせる。詳細とフォームの表示を妨げないよう、alert ではなく polite にする（005 の件数と同じ） */}
      {state.kind === 'failed' && (
        <p aria-live="polite">審査の目安を表示できませんでした</p>
      )}
      {state.kind === 'success' && (
        <>
          {state.guide.level !== 'NOT_AVAILABLE' && (
            // 見出しが「審査の目安」なので、段階は名前だけにし、見出しのすぐあとに置く（読み上げで見出しの次に読まれる）
            <p className="screening-guide-level">
              {LEVEL_LABELS[state.guide.level]}
            </p>
          )}
          <p>{state.guide.reason}</p>
        </>
      )}
      {/* どの場合も出す（spec FR-003） */}
      <p>
        この目安は、研修用の簡単な参考です。本物の審査の計算（割賦販売法の支払可能見込額など）ではありません。
      </p>
      <p>承認・否決を決めるのは担当者です。</p>
    </section>
  )
}
