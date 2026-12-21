import { useEffect, useState } from 'react'
import toast from 'react-hot-toast'
import api, { apiError } from '../api/client'
import { DataTable, Drawer, FilterSelect, SearchBar, Skeleton, StatusBadge, Toolbar } from '../components/ui'
import { formatDate } from '../utils/roles'

export default function LogsPage() {
  const [q, setQ] = useState('')
  const [module, setModule] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [detail, setDetail] = useState(null)

  async function load() {
    try {
      const { data: res } = await api.get('/activity-logs', { params: { q, module, status, page, size: 10, limit: 100 } })
      setData(res.data)
    } catch (e) { toast.error(apiError(e)) }
  }
  useEffect(() => { load() }, [page, module, status])

  return (
    <div>
      <h1 className="mb-4 text-2xl font-extrabold">Activity logs</h1>
      <Toolbar>
        <SearchBar value={q} onChange={setQ} placeholder="Search logs" />
        <FilterSelect label="Module" value={module} onChange={setModule} options={['', 'AUTH', 'USER', 'BOOK', 'BORROW', 'RESERVATION', 'FINE', 'SUBSCRIPTION', 'ORDER', 'BACKUP'].map((v) => ({ value: v, label: v || 'All modules' }))} />
        <FilterSelect label="Status" value={status} onChange={setStatus} options={['', 'SUCCESS', 'FAILED'].map((v) => ({ value: v, label: v || 'All statuses' }))} />
        <button className="btn-ghost" onClick={load}>Search</button>
        <button className="btn-ghost" onClick={() => { setQ(''); setModule(''); setStatus(''); setTimeout(load, 0) }}>Clear</button>
        <button className="btn-ghost" onClick={load}>Refresh</button>
      </Toolbar>
      {!data && <Skeleton className="h-40" />}
      {data && (
        <DataTable
          columns={[
            { key: 'module', label: 'Module' },
            { key: 'action', label: 'Action' },
            { key: 'actor', label: 'Actor', render: (r) => r.actor?.name },
            { key: 'status', label: 'Status', render: (r) => <StatusBadge value={r.status} /> },
            { key: 'createdAt', label: 'When', render: (r) => formatDate(r.createdAt) },
            { key: 'open', label: '', render: (r) => <button className="btn-ghost" onClick={() => setDetail(r)}>Open</button> },
          ]}
          rows={data.items}
          page={page}
          totalPages={data.totalPages}
          onPage={setPage}
        />
      )}
      <Drawer open={!!detail} title="Log details" onClose={() => setDetail(null)}>
        {detail && <pre className="whitespace-pre-wrap text-sm">{JSON.stringify(detail, null, 2)}</pre>}
      </Drawer>
    </div>
  )
}
