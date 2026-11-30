import { useState } from 'react'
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

/**
 * 申込管理のタブの中身（research.md R12・R16-4）。一覧 → 詳細、一覧 → 新規登録 → 登録の直後の画面 を useState で切り替える（ルーターは使わない）。
 * 一覧に戻るたびに一覧を作り直し、API から最新の状態を読む
 */
export default function ApplicationPage() {
  const [view, setView] = useState<View>({ name: 'list' })
  // 「続けて登録する」で登録フォームを作り直し、入力を空にするための数
  const [formKey, setFormKey] = useState(0)
  // 一覧の条件。一覧に戻るたびに一覧を作り直すが、条件はここで保つ（FR-024、research.md R16-2）
  const [listQuery, setListQuery] = useState<ListQuery>({
    status: '',
    keyword: '',
    page: 1,
  })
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
          onSelect={showDetail}
          initialQuery={listQuery}
          onQueryChange={setListQuery}
        />
      </>
    )
  }
}
