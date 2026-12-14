import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react'
import LoginForm from '../auth/LoginForm'
import { getMe, logout } from '../auth/api'
import type { MeOutcome, Staff } from '../auth/types'
import ApplicationDetail from './ApplicationDetail'
import ApplicationForm from './ApplicationForm'
import ApplicationList from './ApplicationList'
import RegistrationComplete from './RegistrationComplete'
import { SessionExpiredContext } from './sessionExpired'
import type { ListQuery } from './types'

type View =
  | { name: 'list' }
  | { name: 'register' }
  | { name: 'registered'; applicationNumber: string }
  | { name: 'detail'; applicationNumber: string }

type Props = {
  /**
   * 選んでいる「申込管理」タブを押すたびに増える数（FR-023、research.md R16-1）。変わったら、状態とキーワードは保ち、
   * ページだけ1ページ目に戻して一覧を出す（登録フォームの入力は消える）
   */
  backToListSignal?: number
}

type Auth =
  | { kind: 'checking' }
  // expired：申込管理の API が 401 を返した（期限切れ）。ログインの画面に期限切れを知らせる（004 spec FR-009）
  | { kind: 'loggedOut'; expired: boolean }
  // logoutFailed：ログアウトに失敗し、確かめ直すとログインしたままだった（spec FR-021）
  | { kind: 'loggedIn'; staff: Staff; logoutFailed?: boolean }
  | { kind: 'error' }

/** ログイン中の担当者を確かめた結果を、画面の状態にする */
function toAuth(outcome: MeOutcome): Auth {
  if (outcome.kind === 'success') {
    return { kind: 'loggedIn', staff: outcome.staff }
  }
  if (outcome.kind === 'unauthorized') {
    return { kind: 'loggedOut', expired: false }
  }
  return { kind: 'error' }
}

/**
 * 申込管理のタブ（004 spec US1・US3・FR-001・FR-006〜FR-009、research.md R11）。開いたときにログインしているかを確かめ、
 * 確かめているあいだは何も出さない。ログインしていなければログインの画面を、していれば申込管理の画面と担当者名を出す。
 * 申込管理の API が 401 を返したら、入力の途中の内容は残さずに、期限切れを知らせるログインの画面に切り替える。
 * ログインし直すと、期限切れの前の画面ではなく一覧から始める（spec US3-5）
 */
export default function ApplicationPage({ backToListSignal = 0 }: Props) {
  const [auth, setAuth] = useState<Auth>({ kind: 'checking' })
  // ログアウトを送っているあいだは、ボタンを押せなくする（spec FR-021）
  const [loggingOut, setLoggingOut] = useState(false)
  // ログアウトの処理ごとの番号。期限切れで番号を進め、待っていた古い返事を捨てる（PR #62 の2回目のコードレビューの Minor 1）
  const logoutRun = useRef(0)
  const onSessionExpired = useCallback(() => {
    logoutRun.current += 1
    setLoggingOut(false)
    setAuth({ kind: 'loggedOut', expired: true })
  }, [])

  useEffect(() => {
    let current = true
    // 待たない（getMe は失敗も結果として返し、例外を投げない）
    void getMe().then((outcome) => {
      if (current) {
        setAuth(toAuth(outcome))
      }
    })
    return () => {
      current = false
    }
  }, [])

  /** ログアウトのボタンはログイン中にだけ出るので、そのときの担当者を受け取る */
  async function handleLogout(staff: Staff) {
    logoutRun.current += 1
    const run = logoutRun.current
    setLoggingOut(true)
    // 前の失敗の知らせは、押し直したら消す
    setAuth({ kind: 'loggedIn', staff })
    const outcome = await logout()
    // ログアウトの応答は Cookie XSRF-TOKEN を消すだけで、新しい値を入れない。続けてログインできるよう、
    // getMe を呼んで新しいトークンを受け取ってから、ログインの画面を出す（tasks T048 の注記）。
    // ログアウトに失敗したときも、getMe の結果（ログインしたまま、など）に従う
    const next = toAuth(await getMe())
    if (run !== logoutRun.current) {
      // 待っているあいだ（logout・getMe）に期限切れになった。今の画面（ログインし直したあとなど）を古い返事で変えない
      return
    }
    setLoggingOut(false)
    // 失敗して、ログインしたままのときだけ知らせる（spec FR-021）。ログインしていなければ、ログインの画面に進む。
    // 知らせはログイン中の状態の中に持つので、期限切れなどでログインし直すと残らない（PR #62 のコードレビューの Minor 1）
    setAuth(
      outcome.kind !== 'success' && next.kind === 'loggedIn'
        ? { ...next, logoutFailed: true }
        : next,
    )
  }

  if (auth.kind === 'checking') {
    return null
  }
  if (auth.kind === 'error') {
    return (
      <p className="field-error" role="alert">
        ログインの状態を確かめられませんでした。画面を開き直してください
      </p>
    )
  }
  if (auth.kind === 'loggedOut') {
    return (
      <LoginForm
        expired={auth.expired}
        onLoggedIn={(staff) => setAuth({ kind: 'loggedIn', staff })}
      />
    )
  }
  return (
    <SessionExpiredContext.Provider value={onSessionExpired}>
      <ApplicationScreens
        backToListSignal={backToListSignal}
        staffArea={
          <div className="toolbar-end">
            <p>ログイン中：{auth.staff.staffName}</p>
            <button
              type="button"
              className="button-secondary"
              disabled={loggingOut}
              // 待たない（logout・getMe は失敗も結果として返し、例外を投げない）
              onClick={() => void handleLogout(auth.staff)}
            >
              ログアウト
            </button>
            {auth.logoutFailed && (
              <p className="field-error toolbar-message" role="alert">
                ログアウトできませんでした。もう一度お試しください
              </p>
            )}
          </div>
        }
      />
    </SessionExpiredContext.Provider>
  )
}

type ScreensProps = Props & {
  /** ログイン中の担当者名とログアウトのボタン。上の行の右端に出す（tasks T059） */
  staffArea: ReactNode
}

/**
 * 申込管理の画面（research.md R12・R16-4）。一覧 → 詳細、一覧 → 新規登録 → 登録の直後の画面 を useState で切り替える（ルーターは使わない）。
 * 一覧に戻るたびに一覧を作り直し、API から最新の状態を読む
 */
function ApplicationScreens({ backToListSignal = 0, staffArea }: ScreensProps) {
  const [view, setView] = useState<View>({ name: 'list' })
  // 一覧をタブで出し直すとき、一覧を表示中でも作り直して読み直すための数
  const [listKey, setListKey] = useState(0)
  const [seenSignal, setSeenSignal] = useState(backToListSignal)
  // 「続けて登録する」で登録フォームを作り直し、入力を空にするための数
  const [formKey, setFormKey] = useState(0)
  // 一覧の条件。一覧に戻るたびに一覧を作り直すが、条件はここで保つ（FR-024、research.md R16-2）
  const [listQuery, setListQuery] = useState<ListQuery>({
    status: '',
    keyword: '',
    page: 1,
  })
  // タブが押されたことは、描画の中で前の値と比べて知る（useEffect だと、前の画面を一度描いてから切り替わるため。R16-1）
  if (backToListSignal !== seenSignal) {
    setSeenSignal(backToListSignal)
    setView({ name: 'list' })
    setListQuery((query) => ({ ...query, page: 1 }))
    setListKey((key) => key + 1)
  }
  const showList = () => setView({ name: 'list' })
  const showDetail = (applicationNumber: string) =>
    setView({ name: 'detail', applicationNumber })
  const showRegistered = (applicationNumber: string) =>
    setView({ name: 'registered', applicationNumber })
  const showRegister = () => {
    setFormKey((key) => key + 1)
    setView({ name: 'register' })
  }

  // 部品と部品の間のすき間は .stack で1か所で決める（index.css）。中の部品には上下の余白を付けない
  // 上の行：左に「新規登録」（一覧のときだけ）、右端に担当者名とログアウト。狭いときは右のかたまりが次の行に回る（tasks T059、index.css の .toolbar）
  return (
    <div className="stack">
      <div className="toolbar">
        {view.name === 'list' && (
          <button
            type="button"
            className="button-secondary"
            onClick={showRegister}
          >
            新規登録
          </button>
        )}
        {staffArea}
      </div>
      {content()}
    </div>
  )

  function content() {
    if (view.name === 'register') {
      return (
        <>
          <button type="button" className="button-secondary" onClick={showList}>
            一覧に戻る
          </button>
          <ApplicationForm key={formKey} onRegistered={showRegistered} />
        </>
      )
    }
    if (view.name === 'registered') {
      return (
        <RegistrationComplete
          applicationNumber={view.applicationNumber}
          onRegisterAnother={showRegister}
          onShowDetail={showDetail}
          onBackToList={showList}
        />
      )
    }
    if (view.name === 'detail') {
      return (
        <ApplicationDetail
          applicationNumber={view.applicationNumber}
          onBack={showList}
        />
      )
    }
    return (
      <ApplicationList
        key={listKey}
        onSelect={showDetail}
        initialQuery={listQuery}
        onQueryChange={setListQuery}
      />
    )
  }
}
