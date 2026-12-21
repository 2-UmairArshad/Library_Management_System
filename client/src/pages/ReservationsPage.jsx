import { useEffect, useState } from 'react'
import { useSelector } from 'react-redux'
import toast from 'react-hot-toast'
import api, { apiError } from '../api/client'
import { DataTable, EmptyState, FilterSelect, SearchBar, Skeleton, StatusBadge, Toolbar } from '../components/ui'
import { formatDate } from '../utils/roles'

export default function ReservationsPage() {
  const role = useSelector((s) => s.auth.user?.role)
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)

  async function load() {
    try {
      const { data: res } = await api.get('/reservations', { params: { search, status, page, size: 10 } })
      setData(res.data)
    } catch (e) { toast.error(apiError(e)) }
  }
  useEffect(() => { load() }, [page, status])

  async function cancel(id) {
    try {
      if (role === 'USER') await api.put(`/reservations/${id}/cancel`)
      else await api.put(`/reservations/${id}/status`, { status: 'CANCELLED' })
      toast.success('Cancelled'); load()
    } catch (e) { toast.error(apiError(e)) }
  }

  return (
    <div>
      <h1 className="mb-4 text-2xl font-extrabold">Reservations</h1>
      <Toolbar>
        <SearchBar value={search} onChange={setSearch} placeholder="Search member or title" />
        <FilterSelect label="Status" value={status} onChange={setStatus} options={['', 'PENDING', 'RESERVED', 'FULFILLED', 'CANCELLED', 'EXPIRED'].map((v) => ({ value: v, label: v || 'All statuses' }))} />
        <button className="btn-ghost" onClick={load}>Search</button>
        <button className="btn-ghost" onClick={() => { setSearch(''); setStatus(''); setTimeout(load, 0) }}>Clear</button>
        <button className="btn-ghost" onClick={load}>Refresh</button>
      </Toolbar>
      {!data && <Skeleton className="h-40" />}
      {data?.items.length === 0 && <EmptyState title="No reservations" />}
      {data && data.items.length > 0 && (
        <DataTable
          columns={[
            { key: 'book', label: 'Book', render: (r) => r.bookSnapshot?.title },
            { key: 'member', label: 'Member', render: (r) => r.userSnapshot?.email },
            { key: 'status', label: 'Status', render: (r) => <StatusBadge value={r.status} /> },
            { key: 'expiresAt', label: 'Expiry', render: (r) => formatDate(r.expiresAt) },
            { key: 'actions', label: 'Actions', render: (r) => (
              <div className="flex gap-2">
                {['PENDING', 'RESERVED'].includes(r.status) && <button className="btn-ghost" onClick={() => cancel(r.id)}>Cancel</button>}
                {role === 'LIBRARIAN' && ['PENDING', 'RESERVED'].includes(r.status) && (
                  <button className="btn-gold" onClick={async () => {
                    try { await api.put(`/reservations/${r.id}/status`, { status: 'FULFILLED' }); toast.success('Fulfilled'); load() } catch (e) { toast.error(apiError(e)) }
                  }}>Fulfill</button>
                )}
              </div>
            ) },
          ]}
          rows={data.items}
          page={page}
          totalPages={data.totalPages}
          onPage={setPage}
        />
      )}
    </div>
  )
}
