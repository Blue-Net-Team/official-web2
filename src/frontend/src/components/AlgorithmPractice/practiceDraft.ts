import type { ProgrammingLanguage } from '@/apis/schema/assessment.dto'

function draftKey(userId: number, problemId: number, language: ProgrammingLanguage) {
  return `bluenet:practice:${userId}:${problemId}:${language}`
}

export function loadPracticeDraft(
  userId: number,
  problemId: number,
  language: ProgrammingLanguage
): string | null {
  if (typeof window === 'undefined') return null
  try {
    return window.localStorage.getItem(draftKey(userId, problemId, language))
  } catch {
    return null
  }
}

export function savePracticeDraft(
  userId: number,
  problemId: number,
  language: ProgrammingLanguage,
  code: string
) {
  if (typeof window === 'undefined') return
  try {
    window.localStorage.setItem(draftKey(userId, problemId, language), code)
  } catch {
    // 隐私模式或存储已满不影响提交。
  }
}

export function clearPracticeDraft(
  userId: number,
  problemId: number,
  language: ProgrammingLanguage
) {
  if (typeof window === 'undefined') return
  try {
    window.localStorage.removeItem(draftKey(userId, problemId, language))
  } catch {
    // 本地清理失败不阻断代码重置。
  }
}
