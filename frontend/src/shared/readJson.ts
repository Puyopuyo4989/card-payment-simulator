/**
 * 応答の本文を JSON として読み、API の契約（contracts）の型として返す。
 * response.json() の型は any なので、型を決めるところをここにまとめる（ESLint の no-unsafe-assignment。ADR 0017）。
 * 中身が型のとおりかは確かめない（今までどおり、サーバーが契約どおりに返すことを前提にする）
 */
export async function readJson<T>(response: Response): Promise<T> {
  return (await response.json()) as T
}
