import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import toast from 'react-hot-toast'
import api, { apiError } from '../../api/client'
import { Skeleton, StatCard } from '../../components/ui'
import { pkr } from '../../utils/roles'

export default function AdminDashboard() {
  const [data, setData] = useState(null)
  useEffect(() => {
    api.get('/dashboard/admin').then((r) => setData(r.data.data)).catch((e) => toast.error(apiError(e)))
  }, [])
  if (!data) return <Skeleton className="h-40" />
  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-extrabold">Admin dashboard</h1>
      <div className="grid gap-4 md:grid-cols-4">
        <StatCard label="Users" value={data.users} />
        <StatCard label="Pending orders" value={data.pendingOrders} />
        <StatCard label="Outstanding fines" value={pkr(data.outstandingFineAmount)} />
        <StatCard label="Members" value={data.members} />
        <StatCard label="Librarians" value={data.librarians} />
        <StatCard label="Assistants" value={data.assistants} />
        <StatCard label="Suppliers" value={data.suppliers} />
      </div>
      <div className="grid gap-3 sm:grid-cols-3">
        <Link className="card p-4 font-semibold" to="/app/users">Manage users</Link>
        <Link className="card p-4 font-semibold" to="/app/orders">Review orders</Link>
        <Link className="card p-4 font-semibold" to="/app/backups">Backups</Link>
      </div>
      <div className="card p-5">
        <h2 className="mb-3 font-bold">Recent activities</h2>
        <ul className="space-y-2 text-sm">
          {data.recentActivities?.map((log) => (
            <li key={log.id}>{log.module} · {log.action} · {log.details}</li>
          ))}
        </ul>
      </div>
    </div>
  )
}
