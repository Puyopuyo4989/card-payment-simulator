import { useState } from 'react'
import ApplicationPage from './features/application/ApplicationPage'
import InstallmentPage from './features/installment/InstallmentPage'
import RevolvingPage from './features/revolving/RevolvingPage'

const TABS = [
  { id: 'installment', label: '分割払い' },
  { id: 'revolving', label: 'リボ払い' },
  { id: 'application', label: '申込管理' },
] as const

type TabId = (typeof TABS)[number]['id']

/**
 * 見出しと、分割払い・リボ払い・申込管理を切り替えるタブ（002 の research.md R7、003 の R12）。ルーターは使わない。
 * 選んでいないほうは描画しないので、切り替えると入力と結果は消える
 */
export default function App() {
  const [selected, setSelected] = useState<TabId>('installment')
  // 選んでいる「申込管理」タブを押した回数。申込管理に「一覧に戻れ」と知らせる（FR-023、003 の R16-1）
  const [applicationBackToList, setApplicationBackToList] = useState(0)

  function selectTab(id: TabId) {
    if (id === 'application' && selected === 'application') {
      setApplicationBackToList((count) => count + 1)
    }
    setSelected(id)
  }

  return (
    <>
      <header className="app-header">
        <div className="app-header-inner">
          <Logo />
          {/* 狭い画面では <wbr> の位置でだけ折り返す（index.css の .app-title、004 tasks T060） */}
          <h1 className="app-title">
            カード支払
            <wbr />
            シミュレーション
          </h1>
        </div>
      </header>
      <main className="app-main">
        <div role="tablist" className="tabs">
          {TABS.map((tab) => (
            <button
              key={tab.id}
              type="button"
              role="tab"
              id={`${tab.id}-tab`}
              aria-selected={tab.id === selected}
              aria-controls={`${tab.id}-panel`}
              className={tab.id === selected ? 'tab-selected' : undefined}
              onClick={() => selectTab(tab.id)}
            >
              {tab.label}
            </button>
          ))}
        </div>
        <div
          role="tabpanel"
          className="panel"
          id={`${selected}-panel`}
          aria-labelledby={`${selected}-tab`}
        >
          {selected === 'installment' && <InstallmentPage />}
          {selected === 'revolving' && <RevolvingPage />}
          {selected === 'application' && (
            <ApplicationPage backToListSignal={applicationBackToList} />
          )}
        </div>
      </main>
    </>
  )
}

/** ロゴ（このアプリのために作った図。カードと、上に伸びる若葉）。飾りなので、スクリーンリーダーには読ませない */
function Logo() {
  return (
    <svg className="app-logo" viewBox="0 0 40 40" aria-hidden="true">
      <rect width="40" height="40" rx="12" fill="var(--color-brand)" />
      <rect
        x="8"
        y="15"
        width="24"
        height="16"
        rx="3"
        fill="var(--color-on-primary)"
      />
      <rect
        x="8"
        y="19"
        width="24"
        height="3"
        fill="var(--color-primary-soft)"
      />
      <path
        d="M20 15 C20 11 22 8 27 7 C27 11 24 14 20 15 Z"
        fill="var(--color-on-primary)"
      />
    </svg>
  )
}
