import { useEffect, useState } from 'react'
import { useSelector } from 'react-redux'
import toast from 'react-hot-toast'
import api, { apiError } from '../api/client'
import { DataTable, FilterSelect, Modal, SearchBar, Skeleton, StatusBadge, Toolbar } from '../components/ui'
import { pkr } from '../utils/roles'

export default function OrdersPage() {
  const role = useSelector((s) => s.auth.user?.role)
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [detail, setDetail] = useState(null)
  const [createOpen, setCreateOpen] = useState(false)
  const [suppliers, setSuppliers] = useState([])
  const [form, setForm] = useState({ supplierId: '', items: [{ title: '', author: '', requestedQty: 1 }] })

  async function load() {
    try {
      const { data: res } = await api.get('/order', { params: { search, status, page, size: 10 } })
      setData(res.data)
    } catch (e) { toast.error(apiError(e)) }
  }
  useEffect(() => { load() }, [page, status])
  useEffect(() => {
    if (role === 'ADMIN') {
      api.get('/user', { params: { role: 'SUPPLIER', size: 50 } }).then((r) => setSuppliers(r.data.data.items)).catch(() => {})
    }
  }, [role])

  async function open(id) {
    const { data: res } = await api.get(`/order/${id}`)
    setDetail(res.data)
  }

  return (
    <div>
      <h1 className="mb-4 text-2xl font-extrabold">Orders</h1>
      <Toolbar>
        <SearchBar value={search} onChange={setSearch} placeholder="Search supplier or order ID" />
        <FilterSelect label="Status" value={status} onChange={setStatus} options={['', 'PENDING', 'PROCESSED', 'DELIVERED', 'CONFIRMED'].map((v) => ({ value: v, label: v || 'All statuses' }))} />
        <button className="btn-ghost" onClick={load}>Search</button>
        <button className="btn-ghost" onClick={() => { setSearch(''); setStatus(''); setTimeout(load, 0) }}>Clear</button>
        <button className="btn-ghost" onClick={load}>Refresh</button>
        {role === 'ADMIN' && <button className="btn-primary" onClick={() => setCreateOpen(true)}>Create order</button>}
      </Toolbar>
      {!data && <Skeleton className="h-40" />}
      {data && (
        <DataTable
          columns={[
            { key: 'orderId', label: 'Order ID' },
            { key: 'supplierName', label: 'Supplier' },
            { key: 'status', label: 'Status', render: (r) => <StatusBadge value={r.status} /> },
            { key: 'payableTotal', label: 'Payable', render: (r) => pkr(r.payableTotal) },
            { key: 'open', label: '', render: (r) => <button className="btn-ghost" onClick={() => open(r.id)}>Details</button> },
          ]}
          rows={data.items}
          page={page}
          totalPages={data.totalPages}
          onPage={setPage}
        />
      )}
      <Modal open={!!detail} title={detail?.orderId} onClose={() => setDetail(null)} wide>
        {detail && (
          <div className="space-y-3 text-sm">
            <StatusBadge value={detail.status} />
            {detail.items.map((item, i) => (
              <div key={i} className="rounded-xl border p-3">
                <p className="font-semibold">{item.title} · {item.author}</p>
                <p>Requested {item.requestedQty}</p>
                {role === 'SUPPLIER' && detail.status === 'PENDING' ? (
                  <div className="mt-2 grid grid-cols-2 gap-2">
                    <input className="input" type="number" min="0" max={item.requestedQty} value={item.availableQty} onChange={(e) => {
                      const items = [...detail.items]; items[i] = { ...item, availableQty: Number(e.target.value) }; setDetail({ ...detail, items })
                    }} />
                    <input className="input" type="number" min="0" value={item.pricePerUnit} onChange={(e) => {
                      const items = [...detail.items]; items[i] = { ...item, pricePerUnit: Number(e.target.value) }; setDetail({ ...detail, items })
                    }} />
                  </div>
                ) : <p>Available {item.availableQty} · {pkr(item.pricePerUnit)}</p>}
              </div>
            ))}
            <p className="font-bold">Payable total {pkr(detail.payableTotal)}</p>
            {role === 'SUPPLIER' && detail.status === 'PENDING' && (
              <div className="flex gap-2">
                <button className="btn-ghost" onClick={async () => {
                  try { const { data: res } = await api.put(`/order/${detail.id}/save`, { items: detail.items.map((it) => ({ title: it.title, author: it.author, availableQty: it.availableQty, pricePerUnit: it.pricePerUnit })) }); setDetail(res.data); toast.success('Saved') } catch (e) { toast.error(apiError(e)) }
                }}>Save</button>
                <button className="btn-primary" onClick={async () => {
                  try { const { data: res } = await api.put(`/order/${detail.id}/process`, { items: detail.items.map((it) => ({ title: it.title, author: it.author, availableQty: it.availableQty, pricePerUnit: it.pricePerUnit })) }); setDetail(res.data); toast.success('Submitted'); load() } catch (e) { toast.error(apiError(e)) }
                }}>Submit</button>
              </div>
            )}
            {role === 'SUPPLIER' && detail.status === 'PROCESSED' && (
              <button className="btn-primary" onClick={async () => {
                try { const { data: res } = await api.put(`/order/${detail.id}/deliver`); setDetail(res.data); toast.success('Marked delivered'); load() } catch (e) { toast.error(apiError(e)) }
              }}>Mark delivered</button>
            )}
            {role === 'ADMIN' && detail.status === 'DELIVERED' && (
              <button className="btn-primary" onClick={async () => {
                try { const { data: res } = await api.put(`/order/${detail.id}/confirm`); setDetail(res.data); toast.success('Confirmed and inventory updated'); load() } catch (e) { toast.error(apiError(e)) }
              }}>Confirm delivery</button>
            )}
          </div>
        )}
      </Modal>
      <Modal open={createOpen} title="Create order" onClose={() => setCreateOpen(false)} wide>
        <form className="space-y-3" onSubmit={async (e) => {
          e.preventDefault()
          try {
            await api.post('/order', { supplierId: form.supplierId, items: form.items.map((it) => ({ ...it, requestedQty: Number(it.requestedQty) })) })
            toast.success('Order created'); setCreateOpen(false); load()
          } catch (err) { toast.error(apiError(err)) }
        }}>
          <select className="input" value={form.supplierId} onChange={(e) => setForm({ ...form, supplierId: e.target.value })} required>
            <option value="">Select supplier</option>
            {suppliers.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </select>
          {form.items.map((item, i) => (
            <div key={i} className="grid gap-2 md:grid-cols-3">
              <input className="input" placeholder="Title" value={item.title} onChange={(e) => { const items = [...form.items]; items[i] = { ...item, title: e.target.value }; setForm({ ...form, items }) }} required />
              <input className="input" placeholder="Author" value={item.author} onChange={(e) => { const items = [...form.items]; items[i] = { ...item, author: e.target.value }; setForm({ ...form, items }) }} required />
              <input className="input" type="number" min="1" value={item.requestedQty} onChange={(e) => { const items = [...form.items]; items[i] = { ...item, requestedQty: e.target.value }; setForm({ ...form, items }) }} />
            </div>
          ))}
          <button type="button" className="btn-ghost" onClick={() => setForm({ ...form, items: [...form.items, { title: '', author: '', requestedQty: 1 }] })}>Add row</button>
          <button className="btn-primary w-full">Create</button>
        </form>
      </Modal>
    </div>
  )
}
