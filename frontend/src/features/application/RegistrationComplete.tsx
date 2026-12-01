import { useEffect, useRef } from 'react'

type Props = {
  /** 登録した申込の申込番号（登録の API の応答のもの） */
  applicationNumber: string
  /** 「続けて登録する」を押したとき */
  onRegisterAnother: () => void
  /** 「申込詳細を見る」を押したとき */
  onShowDetail: (applicationNumber: string) => void
  /** 「一覧に戻る」を押したとき */
  onBackToList: () => void
}

/**
 * 登録の直後の画面（FR-025、research.md R16-4）。「申込を登録しました」を role="status" で出し、そこにフォーカスを移す。
 * 状態を変える操作は出さない（登録を確定するために要る操作だと誤解させないため）。3つのボタンは、どれかを強く勧める見た目にしない
 */
export default function RegistrationComplete({
  applicationNumber,
  onRegisterAnother,
  onShowDetail,
  onBackToList,
}: Props) {
  const statusRef = useRef<HTMLParagraphElement>(null)
  useEffect(() => {
    statusRef.current?.focus()
  }, [])

  return (
    <>
      <p ref={statusRef} role="status" tabIndex={-1} className="notice">
        申込を登録しました
      </p>
      <p>申込番号 {applicationNumber}</p>
      <div className="form-actions">
        <button
          type="button"
          className="button-secondary"
          onClick={onRegisterAnother}
        >
          続けて登録する
        </button>
        <button
          type="button"
          className="button-secondary"
          onClick={() => onShowDetail(applicationNumber)}
        >
          申込詳細を見る
        </button>
        <button
          type="button"
          className="button-secondary"
          onClick={onBackToList}
        >
          一覧に戻る
        </button>
      </div>
    </>
  )
}
