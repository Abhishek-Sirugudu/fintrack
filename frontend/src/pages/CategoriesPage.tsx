import { useEffect, useState } from 'react'
import { LoaderCircle, Plus, Tags, Trash2 } from 'lucide-react'
import { ApiError } from '../services/apiClient'
import { categoryApi } from '../services/categoryApi'
import type { CategorizationRule, Category } from '../types/category'

function getErrorMessage(error: unknown, fallback: string) {
  return error instanceof ApiError ? error.message : fallback
}

function CategoriesPage() {
  const [categories, setCategories] = useState<Category[]>([])
  const [rules, setRules] = useState<CategorizationRule[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const [categoryName, setCategoryName] = useState('')
  const [creatingCategory, setCreatingCategory] = useState(false)

  const [merchantPattern, setMerchantPattern] = useState('')
  const [selectedCategoryId, setSelectedCategoryId] = useState('')
  const [priority, setPriority] = useState('50')
  const [creatingRule, setCreatingRule] = useState(false)

  useEffect(() => {
    let active = true

    Promise.all([categoryApi.getCategories(), categoryApi.getRules()])
      .then(([loadedCategories, loadedRules]) => {
        if (!active) {
          return
        }
        setCategories(loadedCategories)
        setRules(loadedRules)
        setError(null)
        if (loadedCategories.length > 0) {
          setSelectedCategoryId(
            (current) => current || String(loadedCategories[0].id),
          )
        }
      })
      .catch((err: unknown) => {
        if (active) {
          setError(getErrorMessage(err, 'Failed to load categories and rules'))
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false)
        }
      })

    return () => {
      active = false
    }
  }, [])

  const handleCreateCategory = async (event: React.FormEvent) => {
    event.preventDefault()
    if (!categoryName.trim()) return

    setCreatingCategory(true)
    setError(null)
    try {
      const created = await categoryApi.createCategory({ name: categoryName.trim() })
      setCategories((prev) =>
        [...prev, created].sort((a, b) => a.name.localeCompare(b.name)),
      )
      setCategoryName('')
      setSelectedCategoryId(String(created.id))
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to create category'))
    } finally {
      setCreatingCategory(false)
    }
  }

  const handleDeleteCategory = async (categoryId: number) => {
    setError(null)
    try {
      await categoryApi.deleteCategory(categoryId)
      setCategories((prev) => prev.filter((c) => c.id !== categoryId))
      setRules((prev) => prev.filter((r) => r.categoryId !== categoryId))
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to delete category'))
    }
  }

  const handleCreateRule = async (event: React.FormEvent) => {
    event.preventDefault()
    if (!merchantPattern.trim() || !selectedCategoryId) return

    setCreatingRule(true)
    setError(null)
    try {
      const parsedPriority = Number.parseInt(priority, 10)
      const created = await categoryApi.createRule({
        merchantPattern: merchantPattern.trim(),
        categoryId: Number(selectedCategoryId),
        priority: Number.isNaN(parsedPriority) ? 50 : parsedPriority,
      })
      setRules((prev) => [created, ...prev])
      setMerchantPattern('')
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to create categorization rule'))
    } finally {
      setCreatingRule(false)
    }
  }

  const handleDeleteRule = async (ruleId: number) => {
    setError(null)
    try {
      await categoryApi.deleteRule(ruleId)
      setRules((prev) => prev.filter((r) => r.id !== ruleId))
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to delete categorization rule'))
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">
            Categories &amp; Rules
          </h1>
          <p className="text-sm text-slate-600">
            Manage custom spending categories and per-user merchant categorization rules.
          </p>
        </div>
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {loading ? (
        <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white p-12 text-slate-500">
          <LoaderCircle className="mr-2 h-5 w-5 animate-spin" />
          Loading categories and rules...
        </div>
      ) : (
        <div className="grid gap-6 lg:grid-cols-2">
          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
            <div className="mb-4 flex items-center gap-2">
              <Tags className="h-5 w-5 text-emerald-600" />
              <h2 className="text-lg font-semibold text-slate-900">Categories</h2>
            </div>

            <form onSubmit={handleCreateCategory} className="mb-5 flex gap-2">
              <input
                type="text"
                value={categoryName}
                onChange={(e) => setCategoryName(e.target.value)}
                placeholder="New category name (e.g. Pets)"
                maxLength={100}
                className="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                required
              />
              <button
                type="submit"
                disabled={creatingCategory}
                className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-700 disabled:opacity-50"
              >
                <Plus className="h-4 w-4" />
                Add
              </button>
            </form>

            <ul className="divide-y divide-slate-100">
              {categories.map((category) => (
                <li
                  key={category.id}
                  className="flex items-center justify-between py-2.5 text-sm"
                >
                  <div className="flex items-center gap-2">
                    <span className="font-medium text-slate-800">{category.name}</span>
                    <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs text-slate-600">
                      {category.systemCategory ? 'System' : 'Custom'}
                    </span>
                  </div>
                  {!category.systemCategory && (
                    <button
                      type="button"
                      onClick={() => void handleDeleteCategory(category.id)}
                      className="rounded-lg p-1.5 text-slate-400 hover:bg-rose-50 hover:text-rose-600"
                      title="Delete custom category"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  )}
                </li>
              ))}
            </ul>
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
            <h2 className="mb-4 text-lg font-semibold text-slate-900">
              Merchant Rules
            </h2>

            <form onSubmit={handleCreateRule} className="mb-5 grid gap-2 sm:grid-cols-4">
              <input
                type="text"
                value={merchantPattern}
                onChange={(e) => setMerchantPattern(e.target.value)}
                placeholder="Keyword (e.g. CHEWY)"
                maxLength={100}
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none sm:col-span-2"
                required
              />
              <select
                value={selectedCategoryId}
                onChange={(e) => setSelectedCategoryId(e.target.value)}
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                required
              >
                {categories.map((category) => (
                  <option key={category.id} value={category.id}>
                    {category.name}
                  </option>
                ))}
              </select>
              <div className="flex gap-2">
                <input
                  type="number"
                  min={1}
                  max={1000}
                  value={priority}
                  onChange={(e) => setPriority(e.target.value)}
                  className="w-20 rounded-xl border border-slate-300 px-2 py-2 text-sm focus:border-emerald-500 focus:outline-none"
                  title="Priority (lower runs first)"
                />
                <button
                  type="submit"
                  disabled={creatingRule}
                  className="inline-flex flex-1 items-center justify-center gap-1 rounded-xl bg-emerald-600 px-3 py-2 text-sm font-medium text-white hover:bg-emerald-700 disabled:opacity-50"
                >
                  <Plus className="h-4 w-4" />
                  Add
                </button>
              </div>
            </form>

            <ul className="divide-y divide-slate-100">
              {rules.map((rule) => (
                <li
                  key={rule.id}
                  className="flex items-center justify-between py-2.5 text-sm"
                >
                  <div>
                    <span className="font-mono font-medium text-slate-800">
                      {rule.merchantPattern}
                    </span>
                    <span className="mx-2 text-slate-400">→</span>
                    <span className="text-slate-700">{rule.categoryName}</span>
                    <span className="ml-2 rounded-full bg-slate-100 px-2 py-0.5 text-xs text-slate-600">
                      {rule.systemRule ? 'System' : 'Custom'} · P{rule.priority}
                    </span>
                  </div>
                  {!rule.systemRule && (
                    <button
                      type="button"
                      onClick={() => void handleDeleteRule(rule.id)}
                      className="rounded-lg p-1.5 text-slate-400 hover:bg-rose-50 hover:text-rose-600"
                      title="Delete custom rule"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  )}
                </li>
              ))}
            </ul>
          </section>
        </div>
      )}
    </div>
  )
}

export default CategoriesPage
