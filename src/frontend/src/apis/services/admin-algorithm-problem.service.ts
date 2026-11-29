import { apiClient } from '../client'
import type { PageDTO, ResponseMessage } from '../schema/type'
import type {
  AlgorithmProblemDTO,
  AlgorithmProblemScope,
  AlgorithmProblemUsageDTO,
  CreateAlgorithmProblemRequestDTO,
  UpdateAlgorithmProblemRequestDTO,
} from '../schema/algorithm-problem.dto'
import type { JudgeProblemConfigStatus } from '../schema/assessment.dto'

export const adminAlgorithmProblemService = {
  async list(
    params: {
      keyword?: string
      judgeStatus?: JudgeProblemConfigStatus
      page?: number
      size?: number
    } = {}
  ): Promise<ResponseMessage<PageDTO<AlgorithmProblemDTO>>> {
    return (await apiClient.get('/admin/algorithm-problems', { params })).data
  },
  async get(id: number): Promise<ResponseMessage<AlgorithmProblemDTO>> {
    return (await apiClient.get(`/admin/algorithm-problems/${id}`)).data
  },
  async create(
    data: CreateAlgorithmProblemRequestDTO
  ): Promise<ResponseMessage<AlgorithmProblemDTO>> {
    return (await apiClient.post('/admin/algorithm-problems', data)).data
  },
  async update(
    id: number,
    data: UpdateAlgorithmProblemRequestDTO
  ): Promise<ResponseMessage<AlgorithmProblemDTO>> {
    return (await apiClient.put(`/admin/algorithm-problems/${id}`, data)).data
  },
  async fork(
    id: number,
    scope: AlgorithmProblemScope = 'PRIVATE'
  ): Promise<ResponseMessage<AlgorithmProblemDTO>> {
    return (await apiClient.post(`/admin/algorithm-problems/${id}/fork`, { scope })).data
  },
  async changeScope(
    id: number,
    scope: AlgorithmProblemScope
  ): Promise<ResponseMessage<AlgorithmProblemDTO>> {
    return (await apiClient.put(`/admin/algorithm-problems/${id}/scope`, { scope })).data
  },
  async usages(id: number): Promise<ResponseMessage<AlgorithmProblemUsageDTO[]>> {
    return (await apiClient.get(`/admin/algorithm-problems/${id}/usages`)).data
  },
  async delete(id: number): Promise<ResponseMessage<void>> {
    return (await apiClient.delete(`/admin/algorithm-problems/${id}`)).data
  },
}
