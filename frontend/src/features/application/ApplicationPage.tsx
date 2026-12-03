import { useEffect, useState } from 'react'
import LoginForm from '../auth/LoginForm'
import { getMe } from '../auth/api'
import type { Staff } from '../auth/types'
import ApplicationDetail from './ApplicationDetail'
import ApplicationForm from './ApplicationForm'
import ApplicationList from './ApplicationList'
import RegistrationComplete from './RegistrationComplete'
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
  | { kind: 'loggedOut' }
  | { kind: 'loggedIn'; staff: Staff }
  | { kind: 'error' }

/**
 * 申込管理のタブ（004 spec US1・FR-001・FR-006、research.md R11）。開いたときにログインしているかを確かめ、
 * 確かめているあいだは何も出さない。ログインしていなければログインの画面を、していれば申込管理の画面と担当者名を出す
 */
export default function ApplicationPage({ backToListSignal = 0 }: Props) {
  const [auth, setAuth] = useState<Auth>({ kind: 'checking' })

  useEffect(() => {
    let current = true
    getMe().then((outcome) => {
      if (!current) {
        return
      }
      if (outcome.kind === 'success') {
        setAuth({ kind: 'loggedIn', staff: outcome.staff })
      } else if (outcome.kind === 'unauthorized') {
        setAuth({ kind: 'loggedOut' })
      } else {
        setAuth({ kind: 'error' })
      }
    })
    return () => {
      current = false
    }
  }, [])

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
      <LoginForm onLoggedIn={(staff) => setAuth({ kind: 'loggedIn', staff })} />
    )
  }
  return (
    <div className="stack">
      <p>ログイン中：{auth.staff.staffName}</p>
      <ApplicationScreens backToListSignal={backToListSignal} />
    </div>
  )
}

/**
 * 申込管理の画面（research.md R12・R16-4）。一覧 → 詳細、一覧 → 新規登録 → 登録の直後の画面 を useState で切り替える（ルーターは使わない）。
 * 一覧に戻るたびに一覧を作り直し、API から最新の状態を読む
 */
function ApplicationScreens({ backToListSignal = 0 }: Props) {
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
  return <div className="stack">{content()}</div>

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
      <>
        <div>
          <button
            type="button"
            className="button-secondary"
            onClick={showRegister}
          >
            新規登録
          </button>
        </div>
        <ApplicationList
          key={listKey}
          onSelect={showDetail}
          initialQuery={listQuery}
          onQueryChange={setListQuery}
        />
      </>
    )
  }
}
