export interface Category {
  id: number
  name: string
  systemCategory?: boolean
}

export interface CategoryCreateRequest {
  name: string
}

export interface CategorizationRule {
  id: number
  merchantPattern: string
  categoryId: number
  categoryName: string
  priority: number
  active: boolean
  systemRule: boolean
}

export interface CategorizationRuleCreateRequest {
  merchantPattern: string
  categoryId: number
  priority?: number
}
