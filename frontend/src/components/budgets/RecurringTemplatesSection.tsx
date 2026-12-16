import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Pause, Play, Plus, Repeat, Trash2 } from 'lucide-react'
import ConfirmDialog from '../components/common/ConfirmDialog'
import { ApiError } from '../../services/apiClient'
import { budgetApi } from '../../services/budgetApi'
import type { RecurringBudgetTemplate } from '../../types/budget'
import type { Category } from '../../types/category'

interface RecurringTemplatesSectionProps {
  categories: Category[]
  selectedMonth: string
  currency: string
  onTemplateApplied: () => void
}

function RecurringTemplatesSection({
  categories,
  selectedMonth,
  currency,
  onTemplateApplied,
}: RecurringTemplatesSectionProps) {
  const [templates, setTemplates] = useState<RecurringBudgetTemplate[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [categoryId, setCategoryId] = useState('')
  const [amount, setAmount] = useState('')
  const [threshold, setThreshold] = useState('80')
  const [submitting, setSubmitting] = useState(false)
  const [confirmDelete, setConfirmDelete] =
    useState<RecurringBudgetTemplate | null>(null)

  const loadTemplates = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const response = await budgetApi.getTemplates()
      setTemplates(response)
      if (!categoryId && categories.length > 0) {
        setCategoryId(String(categories[0].id))
      }
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Unable to load recurring budget templates.',
      )
    } finally {
      setLoading(false)
    }
  }, [categories, categoryId])

  useEffect(() => {
    let active = true

    budgetApi
      .getTemplates()
      .then((response) => {
        if (!active) {
          return
        }
        setTemplates(response)
        setError(null)
        if (categories.length > 0) {
          setCategoryId((current) => current || String(categories[0].id))
        }
      })
      .catch((err: unknown) => {
        if (active) {
          setError(
            err instanceof ApiError
              ? err.message
              : 'Unable to load recurring budget templates.',
          )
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
  }, [categories])

  async function handleCreateTemplate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!categoryId || !amount) {
      return
    }
    setSubmitting(true)
    setError(null)
    try {
      await budgetApi.createTemplate({
        categoryId: Number(categoryId),
        amount: Number(amount),
        warningThresholdPercentage: Number(threshold) || 80,
        startMonth: selectedMonth,
      })
      setAmount('')
      await loadTemplates()
      onTemplateApplied()
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Unable to create recurring template.',
      )
    } finally {
      setSubmitting(false)
    }
  }

  async function handleToggleActive(template: RecurringBudgetTemplate) {
    setSubmitting(true)
    setError(null)
    try {
      await budgetApi.updateTemplate(template.id, {
        amount: template.amount,
        warningThresholdPercentage: template.warningThresholdPercentage,
        endMonth: template.endMonth,
        active: !template.active,
        version: template.version,
      })
      await loadTemplates()
      onTemplateApplied()
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Unable to update recurring template.',
      )
    } finally {
      setSubmitting(false)
    }
  }

  async function handleDeleteConfirmed() {
    if (!confirmDelete) {
      return
    }
    setSubmitting(true)
    setError(null)
    try {
      await budgetApi.deleteTemplate(confirmDelete.id, confirmDelete.version)
      setConfirmDelete(null)
      await loadTemplates()
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Unable to delete recurring template.',
      )
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <section className="content-card" aria-label="Recurring monthly templates" style={{ marginTop: '1.5rem' }}>
      <header className="content-card__header">
        <div>
          <h2>
            <Repeat size={18} style={{ verticalAlign: 'text-bottom', marginRight: '0.4rem' }} />
            Recurring monthly templates
          </h2>
          <p>
            Automatically create monthly budgets without overwriting manual entries.
          </p>
        </div>
      </header>

      <div style={{ padding: '1.25rem' }}>
        {error && (
          <div className="form-message form-message--error" role="alert">
            {error}
          </div>
        )}

        <form
          onSubmit={handleCreateTemplate}
          style={{
            display: 'flex',
            gap: '0.75rem',
            flexWrap: 'wrap',
            marginBottom: '1.25rem',
          }}
        >
          <select
            aria-label="Template category"
            value={categoryId}
            onChange={(e) => setCategoryId(e.target.value)}
            required
          >
            {categories.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </select>

          <input
            aria-label="Template monthly limit"
            type="number"
            min="0.01"
            step="0.01"
            placeholder={`Monthly limit (${currency})`}
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            required
          />

          <input
            aria-label="Template warning threshold"
            type="number"
            min={1}
            max={100}
            value={threshold}
            onChange={(e) => setThreshold(e.target.value)}
            title="Warning threshold percentage"
          />

          <button
            className="button button--primary"
            type="submit"
            disabled={submitting || categories.length === 0}
          >
            <Plus size={16} />
            Add recurring template
          </button>
        </form>

        {loading ? (
          <p>Loading recurring templates…</p>
        ) : templates.length === 0 ? (
          <p>No recurring budget templates configured yet.</p>
        ) : (
          <div className="table-scroll">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Category</th>
                  <th>Monthly Limit</th>
                  <th>Start Month</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {templates.map((template) => (
                  <tr key={template.id}>
                    <td>{template.categoryName}</td>
                    <td>
                      {new Intl.NumberFormat(undefined, {
                        style: 'currency',
                        currency,
                      }).format(Number(template.amount))}
                    </td>
                    <td>{template.startMonth}</td>
                    <td>{template.active ? 'Active' : 'Paused'}</td>
                    <td>
                      <div style={{ display: 'flex', gap: '0.5rem' }}>
                        <button
                          type="button"
                          className="button button--secondary"
                          disabled={submitting}
                          onClick={() => void handleToggleActive(template)}
                        >
                          {template.active ? <Pause size={14} /> : <Play size={14} />}
                          {template.active ? 'Pause' : 'Resume'}
                        </button>
                        <button
                          type="button"
                          className="button button--danger"
                          disabled={submitting}
                          onClick={() => setConfirmDelete(template)}
                        >
                          <Trash2 size={14} />
                          Delete
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <ConfirmDialog
        open={confirmDelete !== null}
        title="Delete recurring template?"
        message={`Delete the recurring template for "${confirmDelete?.categoryName ?? ''}"? Existing monthly budgets will be kept.`}
        confirmLabel="Delete template"
        danger
        busy={submitting}
        onConfirm={() => void handleDeleteConfirmed()}
        onCancel={() => setConfirmDelete(null)}
      />
    </section>
  )
}

export default RecurringTemplatesSection
