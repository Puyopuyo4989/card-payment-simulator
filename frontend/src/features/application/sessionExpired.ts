import { createContext, useContext } from 'react'

/**
 * 申込管理の API が unauthorized（401。ログアウト・期限切れ）を返したことを、ApplicationPage に知らせる
 * （004 spec US3-4・FR-009、tasks T048）。ApplicationPage が値を渡し、受けたら期限切れのログインの画面に切り替える。
 * 一覧・詳細・登録・状態の変更・差し戻しは、どれもこれを呼ぶだけにする（入力の途中の内容は残さない）
 */
export const SessionExpiredContext = createContext<() => void>(() => {})

/** unauthorized を受けたときに呼ぶ関数を返す */
export function useSessionExpired(): () => void {
  return useContext(SessionExpiredContext)
}
