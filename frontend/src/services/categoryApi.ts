import type {
  CategorizationRule,
  CategorizationRuleCreateRequest,
  Category,
  CategoryCreateRequest,
} from '../types/category'
import { apiRequest } from './apiClient'

export const categoryApi = {
  getCategories() {
    return apiRequest<Category[]>('/api/v1/categories')
  },
  createCategory(request: CategoryCreateRequest) {
    return apiRequest<Category>('/api/v1/categories', {
      method: 'POST',
      body: JSON.stringify(request),
    })
  },
  deleteCategory(categoryId: number) {
    return apiRequest<void>(`/api/v1/categories/${categoryId}`, {
      method: 'DELETE',
    })
  },
  getRules() {
    return apiRequest<CategorizationRule[]>('/api/v1/categorization-rules')
  },
  createRule(request: CategorizationRuleCreateRequest) {
    return apiRequest<CategorizationRule>('/api/v1/categorization-rules', {
      method: 'POST',
      body: JSON.stringify(request),
    })
  },
  deleteRule(ruleId: number) {
    return apiRequest<void>(`/api/v1/categorization-rules/${ruleId}`, {
      method: 'DELETE',
    })
  },
}
