import { useEffect, useState } from 'react'
import toast from 'react-hot-toast'
import api, { apiError } from '../../api/client'
import { ConfirmDialog, DataTable, FilterSelect, SearchBar, Skeleton, StatusBadge, Toolbar } from '../../components/ui'
import { formatDate } from '../../utils/roles'

export default function BackupsPage() {
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState('')
  const [sort, setSort] = useState('createdAtDesc')
  const [mode, setMode] = useState('REPLACE')
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [confirm, setConfirm] = useState(null)

  async function load() {
    try {
      const { data: res } = await api.get('/backups', { params: { search, status, sort, page, size: 10 } })
      setData(res.data)
    } catch (e) { toast.error(apiError(e)) }
  }
  useEffect(() => { load() }, [page, status, sort])

  return (
    <div>
      <h1 className="mb-4 text-2xl font-extrabold">Backups</h1>
      <Toolbar>
        <SearchBar value={search} onChange={setSearch} placeholder="Search filename" />
        <FilterSelect label="Status" value={status} onChange={setStatus} options={['', 'COMPLETED', 'FAILED', 'RESTORED'].map((v) => ({ value: v, label: v || 'All statuses' }))} />
        <FilterSelect label="Sort" value={sort} onChange={setSort} options={[{ value: 'createdAtDesc', label: 'Newest' }, { value: 'createdAtAsc', label: 'Oldest' }]} />
        <FilterSelect label="Restore mode" value={mode} onChange={setMode} options={[{ value: 'REPLACE', label: 'REPLACE' }, { value: 'MERGE', label: 'MERGE' }]} />
        <button className="btn-ghost" onClick={load}>Search</button>
        <button className="btn-ghost" onClick={() => { setSearch(''); setStatus(''); setTimeout(load, 0) }}>Clear</button>
        <button className="btn-ghost" onClick={load}>Refresh</button>
        <button className="btn-primary" onClick={async () => {
          try { await api.post('/backups'); toast.success('Backup created'); load() } catch (e) { toast.error(apiError(e)) }
        }}>Create backup</button>
      </Toolbar>
      {!data && <Skeleton className="h-40" />}
      {data && (
        <DataTable
          columns={[
            { key: 'fileName', label: 'File' },
            { key: 'status', label: 'Status', render: (r) => <StatusBadge value={r.status} /> },
            { key: 'sizeBytes', label: 'Size' },
            { key: 'createdAt', label: 'Created', render: (r) => formatDate(r.createdAt) },
            { key: 'actions', label: '', render: (r) => (
              <div className="flex gap-2">
                <button className="btn-gold" onClick={async () => {
                  try { await api.post(`/backups/${r.id}/restore`, { mode }); toast.success('Restored. Please sign in again.'); window.location.href = '/login' } catch (e) { toast.error(apiError(e)) }
                }}>Restore</button>
                <button className="btn-ghost" onClick={() => setConfirm(r)}>Delete</button>
              </div>
            ) },
          ]}
          rows={data.items}
          page={page}
          totalPages={data.totalPages}
          onPage={setPage}
        />
      )}
      <ConfirmDialog open={!!confirm} title="Delete backup" message={`Delete ${confirm?.fileName}?`} onCancel={() => setConfirm(null)} onConfirm={async () => {
        try { await api.delete(`/backups/${confirm.id}`); toast.success('Deleted'); setConfirm(null); load() } catch (e) { toast.error(apiError(e)) }
      }} />
    </div>
  )
}
