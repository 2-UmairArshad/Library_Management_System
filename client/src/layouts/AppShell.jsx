import { useEffect, useMemo, useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useDispatch, useSelector } from 'react-redux'
import {
  BookOpen, ClipboardList, CreditCard, LayoutDashboard, LogOut, Menu, Moon, ScrollText,
  Sun, Users, Archive, ShoppingBag, Bookmark, Library, KeyRound,
} from 'lucide-react'
import toast from 'react-hot-toast'
import api from '../api/client'
import { clearUser } from '../store/authSlice'

const NAV = {
  USER: [
    { to: '/app/dashboard', label: 'Dashboard', icon: LayoutDashboard },
    { to: '/app/books', label: 'Books', icon: BookOpen },
    { to: '/app/borrowed', label: 'Borrowed Books', icon: Library },
    { to: '/app/reservations', label: 'Reservations', icon: Bookmark },
    { to: '/app/fines', label: 'Fines', icon: CreditCard },
    { to: '/app/credentials', label: 'Update Credentials', icon: KeyRound },
  ],
  LIBRARIAN: [
    { to: '/app/books', label: 'Books', icon: BookOpen },
    { to: '/app/reservations', label: 'Reservations', icon: Bookmark },
    { to: '/app/fines', label: 'Fine Collection', icon: CreditCard },
    { to: '/app/subscriptions', label: 'Subscriptions', icon: ClipboardList },
    { to: '/app/logs', label: 'Activity Logs', icon: ScrollText },
    { to: '/app/credentials', label: 'Update Credentials', icon: KeyRound },
  ],
  LIBRARIAN_ASSISTANT: [
    { to: '/app/books', label: 'Books', icon: BookOpen },
    { to: '/app/reservations', label: 'Reservations', icon: Bookmark },
    { to: '/app/fines', label: 'Fine Collection', icon: CreditCard },
    { to: '/app/logs', label: 'Activity Logs', icon: ScrollText },
    { to: '/app/credentials', label: 'Update Credentials', icon: KeyRound },
  ],
  ADMIN: [
    { to: '/app/admin', label: 'Dashboard', icon: LayoutDashboard },
    { to: '/app/orders', label: 'Orders', icon: ShoppingBag },
    { to: '/app/users', label: 'Users', icon: Users },
    { to: '/app/logs', label: 'Activity Logs', icon: ScrollText },
    { to: '/app/backups', label: 'Backups', icon: Archive },
    { to: '/app/credentials', label: 'Update Credentials', icon: KeyRound },
  ],
  SUPPLIER: [
    { to: '/app/orders', label: 'Orders', icon: ShoppingBag },
    { to: '/app/credentials', label: 'Update Credentials', icon: KeyRound },
  ],
}

export default function AppShell() {
  const user = useSelector((s) => s.auth.user)
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const [open, setOpen] = useState(true)
  const [now, setNow] = useState(new Date())
  const [dark, setDark] = useState(() => localStorage.getItem('lms-theme') === 'dark')
  const items = useMemo(() => NAV[user?.role] || [], [user])

  useEffect(() => {
    const t = setInterval(() => setNow(new Date()), 1000)
    return () => clearInterval(t)
  }, [])

  useEffect(() => {
    document.documentElement.classList.toggle('dark', dark)
    localStorage.setItem('lms-theme', dark ? 'dark' : 'light')
  }, [dark])

  async function logout() {
    try { await api.post('/auth/logout') } catch { /* ignore */ }
    dispatch(clearUser())
    navigate('/login')
    toast.success('Signed out')
  }

  return (
    <div className="min-h-screen lg:flex">
      <aside className={`${open ? 'w-72' : 'w-20'} hidden shrink-0 bg-navy text-white transition-all lg:block`}>
        <div className="flex items-center justify-between p-4">
          {open && <span className="font-extrabold">UET LMS</span>}
          <button className="rounded-lg p-2 hover:bg-white/10" onClick={() => setOpen(!open)} aria-label="Toggle sidebar"><Menu size={18} /></button>
        </div>
        <nav className="space-y-1 px-3">
          {items.map((item) => (
            <NavLink key={item.to} to={item.to} className={({ isActive }) => `flex items-center gap-3 rounded-xl px-3 py-2 text-sm ${isActive ? 'bg-gold text-navy' : 'hover:bg-white/10'}`}>
              <item.icon size={18} />
              {open && item.label}
            </NavLink>
          ))}
          <button onClick={logout} className="flex w-full items-center gap-3 rounded-xl px-3 py-2 text-sm hover:bg-white/10">
            <LogOut size={18} />
            {open && 'Logout'}
          </button>
        </nav>
      </aside>
      <div className="flex min-h-screen flex-1 flex-col">
        <header className="flex items-center justify-between border-b border-slate-200/70 bg-white/70 px-4 py-3 backdrop-blur dark:border-slate-800 dark:bg-slate-900/70">
          <div>
            <p className="text-sm font-semibold">{user?.name}</p>
            <p className="text-xs text-slate-500">{user?.role?.replaceAll('_', ' ')}</p>
          </div>
          <div className="flex items-center gap-3">
            <time className="hidden text-sm sm:block">{now.toLocaleString()}</time>
            <button className="btn-ghost" onClick={() => setDark(!dark)} aria-label="Toggle theme">{dark ? <Sun size={16} /> : <Moon size={16} />}</button>
            <div className="flex h-9 w-9 items-center justify-center rounded-full bg-gold font-bold text-navy">{user?.name?.[0]}</div>
          </div>
        </header>
        <div className="flex gap-2 overflow-x-auto border-b border-slate-200 px-3 py-2 lg:hidden dark:border-slate-800">
          {items.map((item) => (
            <NavLink key={item.to} to={item.to} className="whitespace-nowrap rounded-full bg-white px-3 py-1 text-xs dark:bg-slate-800">{item.label}</NavLink>
          ))}
          <button onClick={logout} className="rounded-full bg-white px-3 py-1 text-xs dark:bg-slate-800">Logout</button>
        </div>
        <main className="flex-1 p-4 md:p-6">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
