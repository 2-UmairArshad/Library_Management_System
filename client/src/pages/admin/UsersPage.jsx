import { useEffect, useState } from 'react'
import toast from 'react-hot-toast'
import api, { apiError } from '../../api/client'
import { ConfirmDialog, DataTable, FilterSelect, Modal, PasswordInput, SearchBar, Skeleton, StatusBadge, Toolbar } from '../../components/ui'

export default function UsersPage() {
  const [search, setSearch] = useState('')
  const [role, setRole] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [createOpen, setCreateOpen] = useState(false)
  const [confirm, setConfirm] = useState(null)
  const [form, setForm] = useState({ name: '', email: '', password: 'Pass@1234', role: 'LIBRARIAN' })

  async function load() {
    try {
      const { data: res } = await api.get('/user', { params: { search, role, status, page, size: 10 } })
      setData(res.data)
    } catch (e) { toast.error(apiError(e)) }
  }
  useEffect(() => { load() }, [page, role, status])

  return (
    <div>
      <h1 className="mb-4 text-2xl font-extrabold">Users</h1>
      <Toolbar>
        <SearchBar value={search} onChange={setSearch} placeholder="Search name or email" />
        <FilterSelect label="Role" value={role} onChange={setRole} options={['', 'USER', 'ADMIN', 'LIBRARIAN', 'LIBRARIAN_ASSISTANT', 'SUPPLIER'].map((v) => ({ value: v, label: v || 'All roles' }))} />
        <FilterSelect label="Status" value={status} onChange={setStatus} options={[{ value: '', label: 'All' }, { value: 'active', label: 'Active' }, { value: 'inactive', label: 'Inactive' }]} />
        <button className="btn-ghost" onClick={load}>Search</button>
        <button className="btn-ghost" onClick={() => { setSearch(''); setRole(''); setStatus(''); setTimeout(load, 0) }}>Clear</button>
        <button className="btn-ghost" onClick={load}>Refresh</button>
        <button className="btn-primary" onClick={() => setCreateOpen(true)}>Add New Account</button>
      </Toolbar>
      {!data && <Skeleton className="h-40" />}
      {data && (
        <DataTable
          columns={[
            { key: 'name', label: 'Name' },
            { key: 'email', label: 'Email' },
            { key: 'role', label: 'Role' },
            { key: 'active', label: 'Status', render: (r) => <StatusBadge value={r.active ? 'ACTIVE' : 'EXPIRED'} /> },
            { key: 'actions', label: '', render: (r) => r.role === 'ADMIN' ? 'Protected' : (
              <div className="flex flex-wrap gap-2">
                <select className="input w-40" defaultValue={r.role} onChange={async (e) => {
                  try { await api.put(`/user/${r.id}/role`, { role: e.target.value }); toast.success('Role updated'); load() } catch (err) { toast.error(apiError(err)) }
                }}>
                  <option>USER</option><option>LIBRARIAN</option><option>LIBRARIAN_ASSISTANT</option><option>SUPPLIER</option>
                </select>
                <button className="btn-ghost" onClick={async () => {
                  try { await api.put(`/user/${r.id}/status`, { active: !r.active }); load() } catch (err) { toast.error(apiError(err)) }
                }}>{r.active ? 'Deactivate' : 'Activate'}</button>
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
      <Modal open={createOpen} title="Add new account" onClose={() => setCreateOpen(false)}>
        <form className="space-y-3" onSubmit={async (e) => {
          e.preventDefault()
          try { await api.post('/user', form); toast.success('Account created'); setCreateOpen(false); load() } catch (err) { toast.error(apiError(err)) }
        }}>
          <input className="input" placeholder="Name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
          <input className="input" placeholder="Email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} required />
          <PasswordInput id="new-account-password" className="input" placeholder="Password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} required autoComplete="new-password" />
          <select className="input" value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value })}>
            <option>LIBRARIAN</option><option>LIBRARIAN_ASSISTANT</option><option>SUPPLIER</option>
          </select>
          <button className="btn-primary w-full">Create</button>
        </form>
      </Modal>
      <ConfirmDialog open={!!confirm} title="Delete user" message={`Delete ${confirm?.email}? Active borrows become lost.`} onCancel={() => setConfirm(null)} onConfirm={async () => {
        try { await api.delete(`/user/${confirm.id}`); toast.success('Deleted'); setConfirm(null); load() } catch (e) { toast.error(apiError(e)) }
      }} />
    </div>
  )
}
