import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Bar, BarChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import api, { apiError } from '../../api/client'
import { Skeleton, StatCard } from '../../components/ui'
import { pkr } from '../../utils/roles'
import toast from 'react-hot-toast'

export default function UserDashboard() {
  const [data, setData] = useState(null)

  useEffect(() => {
    api.get('/borrow/dashboard').then((r) => setData(r.data.data)).catch((e) => toast.error(apiError(e)))
  }, [])

  if (!data) return <div className="grid gap-4 md:grid-cols-4"><Skeleton /><Skeleton /><Skeleton /><Skeleton /></div>

  const chart = [
    { name: 'Borrowed', value: data.currentlyBorrowed },
    { name: 'Overdue', value: data.overdue },
    { name: 'Reserved', value: data.activeReservations },
  ]

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-extrabold">Member dashboard</h1>
      <div className="grid gap-4 md:grid-cols-4">
        <StatCard label="Currently borrowed" value={data.currentlyBorrowed} />
        <StatCard label="Overdue" value={data.overdue} />
        <StatCard label="Reservations" value={data.activeReservations} />
        <StatCard label="Outstanding fines" value={pkr(data.outstandingFineTotal)} />
      </div>
      <div className="grid gap-4 lg:grid-cols-2">
        <div className="card p-5">
          <h2 className="mb-2 font-bold">Subscription</h2>
          <p>{data.subscription?.plan} · {data.subscription?.status}</p>
          <p className="text-sm text-slate-500">Borrow limit {data.subscription?.borrowLimit} · Reservation quota {data.subscription?.reservationLimit}</p>
        </div>
        <div className="card h-56 p-5">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={chart}><XAxis dataKey="name" /><YAxis allowDecimals={false} /><Tooltip /><Bar dataKey="value" fill="#1E2A5A" radius={8} /></BarChart>
          </ResponsiveContainer>
        </div>
      </div>
      <div className="grid gap-3 sm:grid-cols-4">
        {[['Books', '/app/books'], ['Borrowed', '/app/borrowed'], ['Reservations', '/app/reservations'], ['Fines', '/app/fines']].map(([label, to]) => (
          <Link key={to} to={to} className="card p-4 font-semibold hover:-translate-y-1 transition">{label}</Link>
        ))}
      </div>
    </div>
  )
}
