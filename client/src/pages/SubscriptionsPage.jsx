import { useEffect, useState } from 'react'
import toast from 'react-hot-toast'
import api, { apiError } from '../api/client'
import { DataTable, FilterSelect, Modal, SearchBar, Skeleton, StatusBadge, Toolbar } from '../components/ui'
import { formatDate } from '../utils/roles'

export default function SubscriptionsPage() {
  const [search, setSearch] = useState('')
  const [plan, setPlan] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [edit, setEdit] = useState(null)
  const [nextPlan, setNextPlan] = useState('BASIC')

  async function load() {
    try {
      const { data: res } = await api.get('/subscriptions', { params: { search, plan, status, page, size: 10 } })
      setData(res.data)
    } catch (e) { toast.error(apiError(e)) }
  }
  useEffect(() => { load() }, [page, plan, status])

  return (
    <div>
      <h1 className="mb-4 text-2xl font-extrabold">Subscriptions</h1>
      <Toolbar>
        <SearchBar value={search} onChange={setSearch} placeholder="Search email" />
        <FilterSelect label="Plan" value={plan} onChange={setPlan} options={['', 'BASIC', 'STANDARD', 'PREMIUM'].map((v) => ({ value: v, label: v || 'All plans' }))} />
        <FilterSelect label="Status" value={status} onChange={setStatus} options={['', 'ACTIVE', 'EXPIRED', 'NONE'].map((v) => ({ value: v, label: v || 'All statuses' }))} />
        <button className="btn-ghost" onClick={load}>Search</button>
        <button className="btn-ghost" onClick={() => { setSearch(''); setPlan(''); setStatus(''); setTimeout(load, 0) }}>Clear</button>
        <button className="btn-ghost" onClick={load}>Refresh</button>
      </Toolbar>
      {!data && <Skeleton className="h-40" />}
      {data && (
        <DataTable
          columns={[
            { key: 'userEmail', label: 'Email' },
            { key: 'plan', label: 'Plan', render: (r) => <StatusBadge value={r.plan} /> },
            { key: 'status', label: 'Status', render: (r) => <StatusBadge value={r.status} /> },
            { key: 'expiryDate', label: 'Expiry', render: (r) => formatDate(r.expiryDate) },
            { key: 'edit', label: '', render: (r) => <button className="btn-ghost" onClick={() => { setEdit(r); setNextPlan(r.plan) }}>Edit plan</button> },
          ]}
          rows={data.items}
          page={page}
          totalPages={data.totalPages}
          onPage={setPage}
        />
      )}
      <Modal open={!!edit} title="Update plan" onClose={() => setEdit(null)}>
        <select className="input mb-3" value={nextPlan} onChange={(e) => setNextPlan(e.target.value)}>
          <option>BASIC</option><option>STANDARD</option><option>PREMIUM</option>
        </select>
        <button className="btn-primary w-full" onClick={async () => {
          try {
            await api.put(`/subscriptions/${edit.userId}`, { plan: nextPlan })
            toast.success('Plan updated'); setEdit(null); load()
          } catch (e) { toast.error(apiError(e)) }
        }}>Save</button>
      </Modal>
    </div>
  )
}
