/**
 * E2E の担当者。E2E の中だけで使う、架空の値（constitution 原則IV・VII）。
 * E2E の DB は毎回まっさらなので、アプリの起動のときに、この値で最初の担当者が作られる（004 spec FR-014）。
 */
export const E2E_STAFF = {
  loginId: 'e2e-staff-a',
  name: 'テスト 担当E2E',
  password: 'e2e-password-0001',
} as const
