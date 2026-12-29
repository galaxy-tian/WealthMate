export const assessmentSteps = ['基本信息', '风险偏好', '投资经验', '测评结果']

// 最后一步留给结果页。各答题页的题量相差至多一道，少于三道时不创建空页。
export function assessmentPages<T>(questions: T[]) {
  const count = Math.min(assessmentSteps.length - 1, questions.length)
  return Array.from({ length: count }, (_, index) => {
    const start = Math.ceil(index * questions.length / count)
    const end = Math.ceil((index + 1) * questions.length / count)
    return { start, questions: questions.slice(start, end) }
  })
}
