import { useEffect, useState } from 'react'
import { useSelector } from 'react-redux'
import toast from 'react-hot-toast'
import api, { apiError } from '../api/client'
import { DataTable, EmptyState, FilterSelect, Modal, SearchBar, Skeleton, StatusBadge, Toolbar } from '../components/ui'
import { formatDate, pkr } from '../utils/roles'

export default function FinesPage() {
  const role = useSelector((s) => s.auth.user?.role)
  const staff = role !== 'USER'
  const [tab, setTab] = useState(staff ? 'outstanding' : '')
  const [search, setSearch] = useState('')
  const [type, setType] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [detail, setDetail] = useState(null)

  async function load() {
    try {
      const paid = staff ? (tab === 'paid' ? 'paid' : 'outstanding') : tab
      const { data: res } = await api.get('/fines', { params: { search, type, paid, page, size: 10 } })
      setData(res.data)
    } catch (e) { toast.error(apiError(e)) }
  }
  useEffect(() => { load() }, [page, tab, type])

  return (
    <div>
      <h1 className="mb-4 text-2xl font-extrabold">{staff ? 'Fine collection' : 'My fines'}</h1>
      {staff && (
        <div className="mb-3 flex gap-2">
          <button className={tab === 'outstanding' ? 'btn-primary' : 'btn-ghost'} onClick={() => setTab('outstanding')}>Outstanding</button>
          <button className={tab === 'paid' ? 'btn-primary' : 'btn-ghost'} onClick={() => setTab('paid')}>Paid History</button>
        </div>
      )}
      <Toolbar>
        <SearchBar value={search} onChange={setSearch} placeholder="Search email or title" />
        <FilterSelect label="Type" value={type} onChange={setType} options={[{ value: '', label: 'All types' }, { value: 'OVERDUE', label: 'Overdue' }, { value: 'DAMAGE', label: 'Damage' }, { value: 'LOST', label: 'Lost' }]} />
        {!staff && <FilterSelect label="Paid" value={tab} onChange={setTab} options={[{ value: '', label: 'All' }, { value: 'paid', label: 'Paid' }, { value: 'unpaid', label: 'Unpaid' }]} />}
        <button className="btn-ghost" onClick={load}>Search</button>
        <button className="btn-ghost" onClick={() => { setSearch(''); setType(''); setTimeout(load, 0) }}>Clear</button>
        <button className="btn-ghost" onClick={load}>Refresh</button>
      </Toolbar>
      {!data && <Skeleton className="h-40" />}
      {data?.items.length === 0 && <EmptyState title="No fines found" />}
      {data && data.items.length > 0 && (
        <DataTable
          columns={[
            { key: 'fineId', label: 'Fine ID' },
            { key: 'email', label: 'Member', render: (r) => r.userSnapshot?.email },
            { key: 'type', label: 'Type', render: (r) => <StatusBadge value={r.type} /> },
            { key: 'amount', label: 'Amount', render: (r) => pkr(r.amount) },
            { key: 'paid', label: 'Status', render: (r) => <StatusBadge value={r.paid ? 'SUCCESS' : 'PENDING'} /> },
            { key: 'actions', label: '', render: (r) => (
              <div className="flex gap-2">
                <button className="btn-ghost" onClick={() => setDetail(r)}>Details</button>
                {staff && !r.paid && <button className="btn-gold" onClick={async () => {
                  try { await api.post(`/fines/collect/${r.borrowId}`); toast.success('Payment collected'); load() } catch (e) { toast.error(apiError(e)) }
                }}>Collect</button>}
              </div>
            ) },
          ]}
          rows={data.items}
          page={page}
          totalPages={data.totalPages}
          onPage={setPage}
        />
      )}
      <Modal open={!!detail} title="Fine details" onClose={() => setDetail(null)}>
        {detail && (
          <div className="space-y-1 text-sm">
            <p>{detail.fineId}</p>
            <p>{detail.bookSnapshot?.title}</p>
            <p>{pkr(detail.amount)} · {detail.paid ? 'Paid' : 'Unpaid'}</p>
            <p>Created {formatDate(detail.createdAt)}</p>
          </div>
        )}
      </Modal>
    </div>
  )
}
