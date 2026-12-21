import { useEffect, useState } from 'react'
import { useSelector } from 'react-redux'
import toast from 'react-hot-toast'
import api, { apiError } from '../api/client'
import { BookCover, ConfirmDialog, EmptyState, FilterSelect, Modal, SearchBar, Skeleton, StatusBadge, Toolbar } from '../components/ui'
import { pkr } from '../utils/roles'

export default function BooksPage() {
  const role = useSelector((s) => s.auth.user?.role)
  const staff = role === 'LIBRARIAN' || role === 'LIBRARIAN_ASSISTANT'
  const librarian = role === 'LIBRARIAN'
  const [search, setSearch] = useState('')
  const [availability, setAvailability] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [detail, setDetail] = useState(null)
  const [formOpen, setFormOpen] = useState(false)
  const [edit, setEdit] = useState(null)
  const [issueOpen, setIssueOpen] = useState(false)
  const [returnOpen, setReturnOpen] = useState(false)
  const [confirm, setConfirm] = useState(null)
  const [fineSummary, setFineSummary] = useState(null)
  const [form, setForm] = useState({ title: '', author: '', isbn: '', price: 0, copyCount: 1, conditionLevel: 4, section: 'General', shelfNo: 'A1' })
  const [issue, setIssue] = useState({ email: '', bookId: '' })
  const [ret, setRet] = useState({ email: '', bookId: '', returnCondition: 4, lost: false })

  async function load() {
    try {
      const { data: res } = await api.get('/book', { params: { search, availability, page, size: 8 } })
      setData(res.data)
    } catch (e) { toast.error(apiError(e)) }
  }

  useEffect(() => { load() }, [page])

  async function openDetail(id) {
    const { data: res } = await api.get(`/book/${id}`)
    setDetail(res.data)
  }

  async function reserve(id) {
    try {
      await api.post('/reservations', { bookId: id })
      toast.success('Reservation placed')
    } catch (e) { toast.error(apiError(e)) }
  }

  async function saveBook(e) {
    e.preventDefault()
    try {
      if (edit) {
        if (librarian) await api.put(`/book/${edit.id}`, { title: form.title, author: form.author, price: Number(form.price) })
        await api.post(`/book/${edit.id}/copies`, { count: 1, conditionLevel: Number(form.conditionLevel), section: form.section, shelfNo: form.shelfNo })
      } else {
        await api.post('/book', { ...form, price: Number(form.price), copyCount: Number(form.copyCount), conditionLevel: Number(form.conditionLevel) })
      }
      toast.success('Saved')
      setFormOpen(false)
      load()
    } catch (err) { toast.error(apiError(err)) }
  }

  return (
    <div>
      <h1 className="mb-4 text-2xl font-extrabold">{staff ? 'Book inventory' : 'Catalog'}</h1>
      <Toolbar>
        <SearchBar value={search} onChange={setSearch} placeholder="Search title, author, ISBN" />
        {staff && <FilterSelect label="Availability" value={availability} onChange={setAvailability} options={[{ value: '', label: 'All' }, { value: 'available', label: 'Available' }, { value: 'unavailable', label: 'Unavailable' }]} />}
        <button className="btn-ghost" onClick={() => { setPage(0); load() }}>Search</button>
        <button className="btn-ghost" onClick={() => { setSearch(''); setAvailability(''); setPage(0); setTimeout(load, 0) }}>Clear</button>
        <button className="btn-ghost" onClick={load}>Refresh</button>
        {staff && <button className="btn-primary" onClick={() => { setEdit(null); setFormOpen(true) }}>Add Book</button>}
        {staff && <button className="btn-gold" onClick={() => setIssueOpen(true)}>Issue</button>}
        {staff && <button className="btn-gold" onClick={() => setReturnOpen(true)}>Return</button>}
      </Toolbar>
      {!data && <div className="grid gap-4 md:grid-cols-4"><Skeleton className="h-56" /><Skeleton className="h-56" /></div>}
      {data && data.items.length === 0 && <EmptyState title="No books found" />}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {data?.items.map((book) => (
          <article key={book.id} className="card p-4">
            <BookCover title={book.title} />
            <h2 className="mt-3 font-bold">{book.title}</h2>
            <p className="text-sm text-slate-500">{book.author}</p>
            <div className="mt-2 flex items-center justify-between text-sm">
              <StatusBadge value={book.availableCopies > 0 ? 'AVAILABLE' : 'UNAVAILABLE'} />
              <span>{book.availableCopies}/{book.totalCopies} available</span>
            </div>
            <div className="mt-3 flex flex-wrap gap-2">
              <button className="btn-ghost" onClick={() => openDetail(book.id)}>View Details</button>
              {role === 'USER' && book.availableCopies === 0 && <button className="btn-gold" onClick={() => reserve(book.id)}>Reserve</button>}
              {staff && <button className="btn-ghost" onClick={() => { setEdit(book); setForm({ ...form, title: book.title, author: book.author, price: book.price }); setFormOpen(true) }}>Edit</button>}
              {librarian && <button className="btn-ghost" onClick={() => setConfirm(book)}>Delete</button>}
            </div>
          </article>
        ))}
      </div>
      {data && (
        <div className="mt-4 flex justify-end gap-2">
          <button className="btn-ghost" disabled={page <= 0} onClick={() => setPage(page - 1)}>Prev</button>
          <button className="btn-ghost" disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Next</button>
        </div>
      )}

      <Modal open={!!detail} title={detail?.title} onClose={() => setDetail(null)} wide>
        {detail && (
          <div className="space-y-3 text-sm">
            <p>{detail.author} · ISBN {detail.isbn} · {pkr(detail.price)}</p>
            <p>{detail.availableCopies} copies available</p>
            {staff && detail.copies?.map((copy) => (
              <div key={copy.id} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3">
                <span>{copy.copyCode} · {copy.section}/{copy.shelfNo} · cond {copy.conditionLevel}</span>
                <StatusBadge value={copy.status} />
                <button className="btn-ghost" onClick={async () => {
                  const section = prompt('Section', copy.section)
                  const shelfNo = prompt('Shelf', copy.shelfNo)
                  if (!section || !shelfNo) return
                  try {
                    await api.put(`/book/copies/${copy.id}`, { section, shelfNo, conditionLevel: copy.conditionLevel, status: copy.status })
                    toast.success('Copy updated'); openDetail(detail.id)
                  } catch (e) { toast.error(apiError(e)) }
                }}>Update location</button>
                <button className="btn-ghost" onClick={async () => {
                  try { await api.delete(`/book/copies/${copy.id}`); toast.success('Copy deleted'); openDetail(detail.id); load() } catch (e) { toast.error(apiError(e)) }
                }}>Delete copy</button>
              </div>
            ))}
          </div>
        )}
      </Modal>

      <Modal open={formOpen} title={edit ? 'Edit book & copies' : 'Add book'} onClose={() => setFormOpen(false)}>
        <form className="space-y-3" onSubmit={saveBook}>
          {(!edit || librarian) && <>
            <input className="input" placeholder="Title" value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} required />
            <input className="input" placeholder="Author" value={form.author} onChange={(e) => setForm({ ...form, author: e.target.value })} required />
            <input className="input" type="number" min="0" placeholder="Price" value={form.price} onChange={(e) => setForm({ ...form, price: e.target.value })} required />
          </>}
          {!edit && <input className="input" placeholder="ISBN optional" value={form.isbn} onChange={(e) => setForm({ ...form, isbn: e.target.value })} />}
          {!edit && <input className="input" type="number" min="1" value={form.copyCount} onChange={(e) => setForm({ ...form, copyCount: e.target.value })} />}
          <input className="input" type="number" min="1" max="4" value={form.conditionLevel} onChange={(e) => setForm({ ...form, conditionLevel: e.target.value })} />
          <input className="input" placeholder="Section" value={form.section} onChange={(e) => setForm({ ...form, section: e.target.value })} />
          <input className="input" placeholder="Shelf" value={form.shelfNo} onChange={(e) => setForm({ ...form, shelfNo: e.target.value })} />
          <button className="btn-primary w-full">Save</button>
        </form>
      </Modal>

      <Modal open={issueOpen} title="Issue book" onClose={() => setIssueOpen(false)}>
        <form className="space-y-3" onSubmit={async (e) => {
          e.preventDefault()
          try { await api.post('/borrow/issue', issue); toast.success('Issued'); setIssueOpen(false); load() } catch (err) { toast.error(apiError(err)) }
        }}>
          <input className="input" placeholder="Member email" value={issue.email} onChange={(e) => setIssue({ ...issue, email: e.target.value })} required />
          <input className="input" placeholder="Book ID" value={issue.bookId} onChange={(e) => setIssue({ ...issue, bookId: e.target.value })} required />
          <button className="btn-primary w-full">Issue</button>
        </form>
      </Modal>

      <Modal open={returnOpen} title="Return book" onClose={() => { setReturnOpen(false); setFineSummary(null) }}>
        <form className="space-y-3" onSubmit={async (e) => {
          e.preventDefault()
          try {
            const { data: res } = await api.post('/borrow/return', { ...ret, returnCondition: Number(ret.returnCondition) })
            setFineSummary(res.data.fineSummary)
            toast.success('Return processed'); load()
          } catch (err) { toast.error(apiError(err)) }
        }}>
          <input className="input" placeholder="Member email" value={ret.email} onChange={(e) => setRet({ ...ret, email: e.target.value })} required />
          <input className="input" placeholder="Book ID" value={ret.bookId} onChange={(e) => setRet({ ...ret, bookId: e.target.value })} required />
          <input className="input" type="number" min="1" max="4" value={ret.returnCondition} onChange={(e) => setRet({ ...ret, returnCondition: e.target.value })} />
          <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={ret.lost} onChange={(e) => setRet({ ...ret, lost: e.target.checked })} /> Mark lost</label>
          <button className="btn-primary w-full">Return</button>
        </form>
        {fineSummary && (
          <div className="mt-4 rounded-xl bg-ivory p-3 text-sm dark:bg-slate-800">
            <p className="font-bold">Fine Summary</p>
            {fineSummary.fines?.length ? fineSummary.fines.map((f) => <p key={f.id}>{f.type}: {pkr(f.amount)}</p>) : <p>No fines</p>}
            <p className="mt-2 font-semibold">Total {pkr(fineSummary.total)}</p>
          </div>
        )}
      </Modal>

      <ConfirmDialog open={!!confirm} title="Delete book" message={`Delete ${confirm?.title}?`} onCancel={() => setConfirm(null)} onConfirm={async () => {
        try { await api.delete(`/book/${confirm.id}`); toast.success('Deleted'); setConfirm(null); load() } catch (e) { toast.error(apiError(e)) }
      }} />
    </div>
  )
}
