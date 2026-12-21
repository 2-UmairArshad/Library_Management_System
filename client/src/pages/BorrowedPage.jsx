import { useEffect, useState } from 'react'
import toast from 'react-hot-toast'
import api, { apiError } from '../api/client'
import { EmptyState, Modal, SearchBar, Skeleton, StatusBadge, Toolbar } from '../components/ui'
import { formatDate } from '../utils/roles'

export default function BorrowedPage() {
  const [tab, setTab] = useState('active')
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [detail, setDetail] = useState(null)

  async function load() {
    try {
      const { data: res } = await api.get('/borrow', { params: { tab, search, page, size: 10 } })
      setData(res.data)
    } catch (e) { toast.error(apiError(e)) }
  }
  useEffect(() => { load() }, [tab, page])

  return (
    <div>
      <h1 className="mb-4 text-2xl font-extrabold">Borrowed books</h1>
      <div className="mb-3 flex gap-2">
        {['active', 'overdue', 'returned'].map((t) => (
          <button key={t} className={tab === t ? 'btn-primary' : 'btn-ghost'} onClick={() => { setTab(t); setPage(0) }}>{t}</button>
        ))}
      </div>
      <Toolbar>
        <SearchBar value={search} onChange={setSearch} placeholder="Search title or author" />
        <button className="btn-ghost" onClick={load}>Search</button>
        <button className="btn-ghost" onClick={() => { setSearch(''); setTimeout(load, 0) }}>Clear</button>
        <button className="btn-ghost" onClick={load}>Refresh</button>
      </Toolbar>
      {!data && <Skeleton className="h-40" />}
      {data?.items.length === 0 && <EmptyState title="No borrowed books in this tab" />}
      <div className="space-y-3">
        {data?.items.map((row) => (
          <div key={row.id} className="card flex flex-wrap items-center justify-between gap-3 p-4">
            <div>
              <p className="font-bold">{row.bookSnapshot?.title}</p>
              <p className="text-sm text-slate-500">{row.bookSnapshot?.author} · due {formatDate(row.dueDate)}</p>
            </div>
            <StatusBadge value={row.overdue ? 'OVERDUE' : row.status} />
            <button className="btn-ghost" onClick={async () => {
              const { data: res } = await api.get(`/borrow/${row.id}`)
              setDetail(res.data)
            }}>Details</button>
          </div>
        ))}
      </div>
      <Modal open={!!detail} title="Borrow details" onClose={() => setDetail(null)}>
        {detail && <pre className="whitespace-pre-wrap text-sm">{JSON.stringify(detail, null, 2)}</pre>}
      </Modal>
    </div>
  )
}
