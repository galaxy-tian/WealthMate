export interface KycQuestion {
  id: number
  questionCode?: string
  questionText?: string
  questionType?: string
  sortNo?: number
  status?: string
}

export interface KycOption {
  id: number
  questionId: number
  optionCode?: string
  optionText?: string
  score?: number
  sortNo?: number
  status?: string
}

export interface KycAnswerItem {
  questionId: number
  optionId?: number
  answerText?: string
}

export interface KycSubmitRequest {
  customerId: number
  answers: KycAnswerItem[]
}

export interface CustomerRiskAssessment {
  id: number
  customerId: number
  batchNo?: string
  totalScore?: number
  riskLevel?: string
  assessTime?: string
  expireTime?: string
  status?: string
  createdAt?: string
}

