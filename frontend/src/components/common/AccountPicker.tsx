import { useMemo, useState } from 'react'
import type { FinancialAccount } from '../../types/account'

interface AccountPickerProps {
  id?: string
  name?: string
  accounts: FinancialAccount[]
  value: string
  onChange: (accountId: string) => void
  placeholder?: string
  includeAllOption?: boolean
  allOptionLabel?: string
  required?: boolean
  disabled?: boolean
  ariaLabel?: string
}

function AccountPicker({
  id,
  name,
  accounts,
  value,
  onChange,
  placeholder = 'Select an account',
  includeAllOption = false,
  allOptionLabel = 'All accounts',
  required = false,
  disabled = false,
  ariaLabel,
}: AccountPickerProps) {
  const [search, setSearch] = useState('')

  const filteredAccounts = useMemo(() => {
    const normalized = search.trim().toLowerCase()
    if (!normalized) {
      return accounts
    }
    return accounts.filter(
      (account) =>
        account.name.toLowerCase().includes(normalized) ||
        account.accountType.toLowerCase().includes(normalized) ||
        String(account.id) === value,
    )
  }, [accounts, search, value])

  return (
    <div className="account-picker">
      {accounts.length > 8 && (
        <input
          type="search"
          className="account-picker__search"
          value={search}
          onChange={(event) => setSearch(event.target.value)}
          placeholder="Filter accounts..."
          aria-label={ariaLabel ? `${ariaLabel} search` : 'Filter accounts'}
          disabled={disabled}
        />
      )}
      <select
        id={id}
        name={name}
        value={value}
        onChange={(event) => onChange(event.target.value)}
        required={required}
        disabled={disabled}
        aria-label={ariaLabel}
      >
        {includeAllOption ? (
          <option value="">{allOptionLabel}</option>
        ) : (
          <option value="">{placeholder}</option>
        )}
        {filteredAccounts.map((account) => (
          <option key={account.id} value={String(account.id)}>
            {account.name} ({account.currency})
          </option>
        ))}
      </select>
    </div>
  )
}

export default AccountPicker
