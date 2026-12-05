import { apiClient } from '../client'
import type { PageDTO, ResponseMessage } from '../schema/type'
import type { ProgrammingLanguage } from '../schema/assessment.dto'
import type {
  PracticeJobPollingResponse,
  PracticeProblemDetail,
  PracticeProblemListItem,
  PracticeRunRequest,
  PracticeSubmissionDetail,
  PracticeSubmissionSummary,
  PracticeSubmitRequest,
  PracticeSubmitResponse,
} from '../schema/algorithm-practice.dto'

const base = '/algorithm-practice'

export const algorithmPracticeService = {
  async listProblems(params: {
    keyword?: string
    language?: ProgrammingLanguage
    page?: number
    size?: number
  }): Promise<ResponseMessage<PageDTO<PracticeProblemListItem>>> {
    return (await apiClient.get(`${base}/problems`, { params })).data
  },
  async getProblem(id: number): Promise<ResponseMessage<PracticeProblemDetail>> {
    return (await apiClient.get(`${base}/problems/${id}`)).data
  },
  async run(
    id: number,
    request: PracticeRunRequest
  ): Promise<ResponseMessage<PracticeSubmitResponse>> {
    return (await apiClient.post(`${base}/problems/${id}/run`, request)).data
  },
  async submit(
    id: number,
    request: PracticeSubmitRequest
  ): Promise<ResponseMessage<PracticeSubmitResponse>> {
    return (await apiClient.post(`${base}/problems/${id}/submissions`, request)).data
  },
  async listSubmissions(
    id: number,
    page = 0,
    size = 10
  ): Promise<ResponseMessage<PageDTO<PracticeSubmissionSummary>>> {
    return (await apiClient.get(`${base}/problems/${id}/submissions`, { params: { page, size } }))
      .data
  },
  async getSubmission(id: number): Promise<ResponseMessage<PracticeSubmissionDetail>> {
    return (await apiClient.get(`${base}/submissions/${id}`)).data
  },
  async getJob(id: number): Promise<ResponseMessage<PracticeJobPollingResponse>> {
    return (await apiClient.get(`${base}/jobs/${id}`, { skipErrorMessage: true })).data
  },
}
