import { useEffect, useEffectEvent, useState } from 'react'
import { fieldErrors } from '../../shared/fieldErrors'
import { formatDateTime } from '../../shared/formatDateTime'
import { list, statusCounts } from './api'
import { useSessionExpired } from './sessionExpired'
import StatusCounts, { type CountsState } from './StatusCounts'
import { STATUS_LABELS, STATUSES } from './statusLabels'
import type {
  ApplicationList as ListResult,
  ApplicationStatus,
  FieldError,
  ListField,
  ListQuery,
} from './types'

type Props = {
  /** 申込番号のボタンを押したとき */
  onSelect: (applicationNumber: string) => void
  /** 最初の条件（一覧に戻ったとき、保っていた条件を渡す。省略は「すべて」・キーワードなし・1ページ目） */
  initialQuery?: ListQuery
  /** 条件が変わったとき（最後のページに直したときも）。入力しただけで「検索」を押していないキーワードでは呼ばない */
  onQueryChange?: (query: ListQuery) => void
}

const FIRST_QUERY: ListQuery = { status: '', keyword: '', page: 1 }

/**
 * 画面に出しているもの。result は最後に読めた一覧（入力の誤りが来ても消さない）、errors はその欄の下に出す誤り、
 * failed は予期しないエラー（一覧も消す）
 */
type Shown = {
  result: ListResult | null
  errors: FieldError<ListField>[]
  failed: boolean
}

/**
 * 申込の一覧（US2）。開くたび・絞り込みを変えるたびに API を呼び、最新の状態を出す。
 * 並びは API が返した順（申込日時の新しい順）のままにし、画面では並べ替えない。
 * 【Should】キーワードは「検索」を押したときに使い、状態やキーワードを変えたら1ページ目に戻る（US4）。
 * キーワード・ページの誤り（51文字のキーワードなど）は、予期しないエラーにせず、その欄の下に出す。
 * 条件は initialQuery で受け取り、変わったら onQueryChange で知らせる（FR-024。一覧に戻ったときに保つため）。
 * 保っていたページが、件数が減って最後のページを超えていたら、最後のページを読み直す（research.md R16-3）
 */
export default function ApplicationList({
  onSelect,
  initialQuery = FIRST_QUERY,
  onQueryChange,
}: Props) {
  const [query, setQuery] = useState<ListQuery>(initialQuery)
  const [keywordInput, setKeywordInput] = useState(initialQuery.keyword)
  const [shown, setShown] = useState<Shown | null>(null)
  const [counts, setCounts] = useState<CountsState>({ kind: 'loading' })
  const onSessionExpired = useSessionExpired()
  const { status, keyword, page } = query
  // 005「担当分のみ」。ないときは、すべての担当
  const mine = query.mine === true

  function changeQuery(next: ListQuery) {
    setQuery(next)
    onQueryChange?.(next)
  }
  // effect の中から呼ぶ。いつも最新の onQueryChange を使い、effect の依存には入れない
  // （入れると、描くたびに作り直されて読み直しが止まらなくなる。003 tasks.md Minor 10）
  const changeQueryFromEffect = useEffectEvent(changeQuery)
  // effect の中から、今の条件（mine を含む）を読む。依存に query を入れずに済む
  const queryFromEffect = useEffectEvent(() => query)

  useEffect(() => {
    // 絞り込みを続けて変えたとき、古い応答で新しい一覧を上書きしない
    let current = true
    // 005：一覧を読むたびに、すべての申込の件数も並べて読む（spec FR-001、research.md R2）。
    // 絞り込みの条件は渡さない（FR-002）。失敗しても一覧とは分けて、件数のところにだけ出す（FR-006）。
    // 読み直しているあいだは、前の件数をそのまま出す
    void statusCounts().then((outcome) => {
      if (!current) {
        return
      }
      if (outcome.kind === 'unauthorized') {
        onSessionExpired()
        return
      }
      setCounts(
        outcome.kind === 'success'
          ? { kind: 'success', counts: outcome.result }
          : { kind: 'failed' },
      )
    })
    // 待たない（list は失敗も結果として返し、例外を投げない）。
    // 「担当分のみ」のときだけ mine を付け、すべての担当のときは今と同じ呼び方にする（005 data-model.md 3）
    const search = mine ? { keyword, page, mine } : { keyword, page }
    void list(status, search).then((outcome) => {
      if (!current) {
        return
      }
      if (outcome.kind === 'unauthorized') {
        onSessionExpired()
        return
      }
      if (outcome.kind === 'success') {
        const lastPage = Math.max(outcome.result.totalPages ?? 1, 1)
        if (
          outcome.result.items.length === 0 &&
          outcome.result.totalPages !== undefined &&
          page > lastPage
        ) {
          // 最後のページを読み直す。そのあいだは「該当なし」を出さず、今の表示のままにする
          changeQueryFromEffect({ ...queryFromEffect(), page: lastPage })
          return
        }
        setShown({ result: outcome.result, errors: [], failed: false })
      } else if (outcome.kind === 'inputError') {
        // 前の一覧は残し、誤りだけを出す
        setShown((previous) => ({
          result: previous?.result ?? null,
          errors: outcome.errors,
          failed: false,
        }))
      } else {
        setShown({ result: null, errors: [], failed: true })
      }
    })
    return () => {
      current = false
    }
  }, [status, keyword, page, mine, onSessionExpired])

  const { attributes: errorAttributes, message: errorMessage } = fieldErrors(
    shown?.errors ?? [],
  )

  return (
    <>
      <StatusCounts state={counts} />
      <div className="form">
        <form
          className="form-field search-field"
          role="search"
          onSubmit={(event) => {
            event.preventDefault()
            changeQuery({ ...query, keyword: keywordInput, page: 1 })
          }}
        >
          <label htmlFor="keywordFilter">キーワード</label>
          <input
            id="keywordFilter"
            type="text"
            value={keywordInput}
            onChange={(event) => setKeywordInput(event.target.value)}
            {...errorAttributes('keyword')}
          />
          <button type="submit" className="button-secondary">
            検索
          </button>
          {errorMessage('keyword')}
        </form>
        <div className="form-field">
          <label htmlFor="statusFilter">状態</label>
          <select
            id="statusFilter"
            value={status}
            onChange={(event) =>
              changeQuery({
                ...query,
                status: event.target.value as ApplicationStatus | '',
                page: 1,
              })
            }
            {...errorAttributes('status')}
          >
            <option value="">すべて</option>
            {STATUSES.map((value) => (
              <option key={value} value={value}>
                {STATUS_LABELS[value]}
              </option>
            ))}
          </select>
          {errorMessage('status')}
        </div>
        {/* 005「担当分のみ」（spec FR-007・FR-011、research.md R7）。「状態」の欄と同じ形にする */}
        <div className="form-field">
          <label htmlFor="staffFilter">担当</label>
          <select
            id="staffFilter"
            value={mine ? 'mine' : ''}
            onChange={(event) =>
              changeQuery({
                ...query,
                mine: event.target.value === 'mine',
                page: 1,
              })
            }
            {...errorAttributes('mine')}
          >
            <option value="">すべての担当</option>
            <option value="mine">担当分のみ</option>
          </select>
          {errorMessage('mine')}
        </div>
      </div>
      {shown === null && <p role="status">読み込み中です</p>}
      {shown?.failed && (
        <p className="field-error" role="alert">
          一覧を読み込めませんでした。もう一度お試しください
        </p>
      )}
      {shown?.result && (
        <ListBody
          result={shown.result}
          pagerAttributes={errorAttributes('page')}
          onSelect={onSelect}
          onPage={(next) => changeQuery({ ...query, page: next })}
        />
      )}
      {errorMessage('page')}
    </>
  )
}

function ListBody({
  result,
  pagerAttributes,
  onSelect,
  onPage,
}: {
  result: ListResult
  /** ページの誤りがあるとき、ページの切り替えと誤りを結び付ける属性 */
  pagerAttributes: { 'aria-describedby'?: string }
  onSelect: (applicationNumber: string) => void
  onPage: (page: number) => void
}) {
  if (result.items.length === 0) {
    return <p>該当する申込はありません</p>
  }
  const { page, totalPages } = result
  return (
    <>
      <div className="table-wrap">
        <table className="schedule-table list-table">
          <thead>
            <tr>
              <th scope="col">申込番号</th>
              <th scope="col">氏名（漢字）</th>
              <th scope="col">状態</th>
              <th scope="col">申込日時</th>
            </tr>
          </thead>
          <tbody>
            {result.items.map((item) => (
              <tr key={item.applicationNumber}>
                <td>
                  <button
                    type="button"
                    className="link-button"
                    onClick={() => onSelect(item.applicationNumber)}
                  >
                    {item.applicationNumber}
                  </button>
                </td>
                <td>{item.nameKanji}</td>
                <td>
                  <span className="status-badge">
                    {STATUS_LABELS[item.status]}
                  </span>
                </td>
                <td>{formatDateTime(item.appliedAt)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {page !== undefined && totalPages !== undefined && (
        <nav
          className="pager"
          aria-label="ページ"
          aria-describedby={pagerAttributes['aria-describedby']}
        >
          <button
            type="button"
            className="button-secondary"
            disabled={page <= 1}
            onClick={() => onPage(page - 1)}
          >
            前へ
          </button>
          <span>
            {page} / {totalPages} ページ
          </span>
          <button
            type="button"
            className="button-secondary"
            disabled={page >= totalPages}
            onClick={() => onPage(page + 1)}
          >
            次へ
          </button>
        </nav>
      )}
    </>
  )
}
