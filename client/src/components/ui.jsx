import { useState } from 'react'
import { motion } from 'framer-motion'
import { Inbox } from 'lucide-react'

export function PasswordInput({ className = 'input', label, id, labelClassName = 'block text-sm font-medium', ...props }) {
  const [visible, setVisible] = useState(false)
  const inputId = id || props.name
  return (
    <div>
      {label && <label className={labelClassName} htmlFor={inputId}>{label}</label>}
      <div className="relative">
        <input
          {...props}
          id={inputId}
          className={`${className} pr-16`}
          type={visible ? 'text' : 'password'}
        />
        <button
          type="button"
          className="absolute inset-y-0 right-1.5 my-auto h-8 rounded-lg px-2 text-xs font-semibold text-navy hover:bg-slate-100 dark:text-gold dark:hover:bg-slate-800"
          onClick={() => setVisible((open) => !open)}
          aria-label={visible ? 'Hide password' : 'See password'}
          aria-pressed={visible}
        >
          {visible ? 'Hide' : 'See'}
        </button>
      </div>
    </div>
  )
}

export function Skeleton({ className = 'h-24' }) {
  return <div className={`animate-pulse rounded-2xl bg-slate-200/80 dark:bg-slate-800 ${className}`} />
}

export function EmptyState({ title, hint }) {
  return (
    <div className="card flex flex-col items-center justify-center gap-2 p-10 text-center">
      <Inbox className="text-gold" />
      <p className="font-semibold">{title}</p>
      {hint && <p className="text-sm text-slate-500">{hint}</p>}
    </div>
  )
}

export function StatusBadge({ value }) {
  const map = {
    ACTIVE: 'bg-emerald-100 text-emerald-800',
    AVAILABLE: 'bg-emerald-100 text-emerald-800',
    RETURNED: 'bg-slate-200 text-slate-700',
    PENDING: 'bg-amber-100 text-amber-800',
    RESERVED: 'bg-indigo-100 text-indigo-800',
    FULFILLED: 'bg-emerald-100 text-emerald-800',
    PROCESSED: 'bg-sky-100 text-sky-800',
    DELIVERED: 'bg-violet-100 text-violet-800',
    CONFIRMED: 'bg-emerald-100 text-emerald-800',
    COMPLETED: 'bg-emerald-100 text-emerald-800',
    RESTORED: 'bg-indigo-100 text-indigo-800',
    EXPIRED: 'bg-rose-100 text-rose-800',
    CANCELLED: 'bg-slate-200 text-slate-700',
    LOST: 'bg-rose-100 text-rose-800',
    UNAVAILABLE: 'bg-amber-100 text-amber-800',
    OVERDUE: 'bg-orange-100 text-orange-800',
    DAMAGE: 'bg-amber-100 text-amber-800',
    FAILED: 'bg-rose-100 text-rose-800',
    SUCCESS: 'bg-emerald-100 text-emerald-800',
    NONE: 'bg-slate-200 text-slate-700',
    BASIC: 'bg-slate-200 text-slate-700',
    STANDARD: 'bg-sky-100 text-sky-800',
    PREMIUM: 'bg-gold/30 text-navy',
  }
  return (
    <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${map[value] || 'bg-slate-100 text-slate-700'}`}>
      {value}
    </span>
  )
}

export function SearchBar({ value, onChange, placeholder = 'Search' }) {
  return (
    <input
      className="input max-w-sm"
      value={value}
      onChange={(e) => onChange(e.target.value)}
      placeholder={placeholder}
      aria-label={placeholder}
    />
  )
}

export function FilterSelect({ value, onChange, options, label }) {
  return (
    <label className="text-sm">
      <span className="sr-only">{label}</span>
      <select className="input" value={value} onChange={(e) => onChange(e.target.value)} aria-label={label}>
        {options.map((opt) => (
          <option key={opt.value} value={opt.value}>{opt.label}</option>
        ))}
      </select>
    </label>
  )
}

export function Modal({ open, title, onClose, children, wide }) {
  if (!open) return null
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-navy/40 p-4" role="dialog" aria-modal="true" aria-label={title}>
      <motion.div
        initial={{ opacity: 0, scale: 0.96, y: 12 }}
        animate={{ opacity: 1, scale: 1, y: 0 }}
        className={`card max-h-[90vh] w-full overflow-auto p-6 ${wide ? 'max-w-3xl' : 'max-w-lg'}`}
      >
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold">{title}</h2>
          <button className="btn-ghost" onClick={onClose} aria-label="Close dialog">Close</button>
        </div>
        {children}
      </motion.div>
    </div>
  )
}

export function Drawer({ open, title, onClose, children }) {
  if (!open) return null
  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-navy/40">
      <motion.aside
        initial={{ x: 40, opacity: 0 }}
        animate={{ x: 0, opacity: 1 }}
        className="h-full w-full max-w-md overflow-auto bg-white p-6 shadow-card dark:bg-slate-900"
        role="dialog"
        aria-label={title}
      >
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold">{title}</h2>
          <button className="btn-ghost" onClick={onClose}>Close</button>
        </div>
        {children}
      </motion.aside>
    </div>
  )
}

export function ConfirmDialog({ open, title, message, onCancel, onConfirm }) {
  return (
    <Modal open={open} title={title} onClose={onCancel}>
      <p className="mb-4 text-sm text-slate-600 dark:text-slate-300">{message}</p>
      <div className="flex justify-end gap-2">
        <button className="btn-ghost" onClick={onCancel}>Cancel</button>
        <button className="btn bg-rose-600 text-white" onClick={onConfirm}>Confirm</button>
      </div>
    </Modal>
  )
}

export function StatCard({ label, value, hint }) {
  return (
    <motion.div whileHover={{ y: -4 }} className="card p-5">
      <p className="text-sm text-slate-500">{label}</p>
      <p className="mt-2 text-3xl font-extrabold">{value}</p>
      {hint && <p className="mt-1 text-xs text-slate-400">{hint}</p>}
    </motion.div>
  )
}

export function DataTable({ columns, rows, sortKey, sortDir, onSort, page, totalPages, onPage }) {
  return (
    <div className="card overflow-hidden">
      <div className="overflow-x-auto">
        <table className="min-w-full text-left text-sm">
          <thead className="bg-navy text-white">
            <tr>
              {columns.map((col) => (
                <th key={col.key} className="px-4 py-3 font-semibold">
                  {col.sortable ? (
                    <button className="focus-ring" onClick={() => onSort(col.key)}>
                      {col.label}{sortKey === col.key ? (sortDir === 'asc' ? ' ↑' : ' ↓') : ''}
                    </button>
                  ) : col.label}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map((row, idx) => (
              <tr key={row.id || idx} className="border-t border-slate-100 dark:border-slate-800">
                {columns.map((col) => (
                  <td key={col.key} className="px-4 py-3 align-top">{col.render ? col.render(row) : row[col.key]}</td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="flex items-center justify-between px-4 py-3 text-sm">
        <span>Page {page + 1} of {Math.max(totalPages, 1)}</span>
        <div className="flex gap-2">
          <button className="btn-ghost" disabled={page <= 0} onClick={() => onPage(page - 1)}>Prev</button>
          <button className="btn-ghost" disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)}>Next</button>
        </div>
      </div>
    </div>
  )
}

export function Toolbar({ children }) {
  return <div className="mb-4 flex flex-wrap items-center gap-2">{children}</div>
}

export function BookCover({ title }) {
  const initials = (title || 'BK').split(' ').slice(0, 2).map((w) => w[0]).join('').toUpperCase()
  return (
    <div className="flex h-36 items-center justify-center rounded-2xl bg-gradient-to-br from-navy via-[#31427f] to-gold text-3xl font-extrabold text-white">
      {initials}
    </div>
  )
}
