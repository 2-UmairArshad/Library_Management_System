import { useEffect } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { useDispatch, useSelector } from 'react-redux'
import { Toaster } from 'react-hot-toast'
import api from './api/client'
import { clearUser, setUser } from './store/authSlice'
import { homeFor } from './utils/roles'
import AppShell from './layouts/AppShell'
import LoginPage from './pages/auth/LoginPage'
import SignupPage from './pages/auth/SignupPage'
import VerifyOtpPage from './pages/auth/VerifyOtpPage'
import ForgotPasswordPage from './pages/auth/ForgotPasswordPage'
import ResetPasswordPage from './pages/auth/ResetPasswordPage'
import UserDashboard from './pages/user/UserDashboard'
import BooksPage from './pages/BooksPage'
import BorrowedPage from './pages/BorrowedPage'
import ReservationsPage from './pages/ReservationsPage'
import FinesPage from './pages/FinesPage'
import CredentialsPage from './pages/CredentialsPage'
import SubscriptionsPage from './pages/SubscriptionsPage'
import LogsPage from './pages/LogsPage'
import AdminDashboard from './pages/admin/AdminDashboard'
import UsersPage from './pages/admin/UsersPage'
import OrdersPage from './pages/OrdersPage'
import BackupsPage from './pages/admin/BackupsPage'

function Guard({ roles, children }) {
  const { user, bootstrapped } = useSelector((s) => s.auth)
  if (!bootstrapped) return <div className="p-8">Loading…</div>
  if (!user) return <Navigate to="/login" replace />
  if (roles && !roles.includes(user.role)) return <Navigate to={homeFor(user.role)} replace />
  return children
}

export default function App() {
  const dispatch = useDispatch()
  const user = useSelector((s) => s.auth.user)

  useEffect(() => {
    api.get('/auth/me').then((r) => dispatch(setUser(r.data.data))).catch(() => dispatch(clearUser()))
    const onUnauth = () => dispatch(clearUser())
    window.addEventListener('lms:unauthorized', onUnauth)
    return () => window.removeEventListener('lms:unauthorized', onUnauth)
  }, [dispatch])

  return (
    <>
      <Toaster position="top-right" />
      <Routes>
        <Route path="/login" element={user ? <Navigate to={homeFor(user.role)} /> : <LoginPage />} />
        <Route path="/signup" element={<SignupPage />} />
        <Route path="/verify-otp" element={<VerifyOtpPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />
        <Route path="/app" element={<Guard><AppShell /></Guard>}>
          <Route path="dashboard" element={<Guard roles={['USER']}><UserDashboard /></Guard>} />
          <Route path="books" element={<Guard roles={['USER', 'LIBRARIAN', 'LIBRARIAN_ASSISTANT']}><BooksPage /></Guard>} />
          <Route path="borrowed" element={<Guard roles={['USER']}><BorrowedPage /></Guard>} />
          <Route path="reservations" element={<Guard roles={['USER', 'LIBRARIAN', 'LIBRARIAN_ASSISTANT']}><ReservationsPage /></Guard>} />
          <Route path="fines" element={<Guard roles={['USER', 'LIBRARIAN', 'LIBRARIAN_ASSISTANT']}><FinesPage /></Guard>} />
          <Route path="credentials" element={<CredentialsPage />} />
          <Route path="subscriptions" element={<Guard roles={['LIBRARIAN']}><SubscriptionsPage /></Guard>} />
          <Route path="logs" element={<Guard roles={['ADMIN', 'LIBRARIAN', 'LIBRARIAN_ASSISTANT']}><LogsPage /></Guard>} />
          <Route path="admin" element={<Guard roles={['ADMIN']}><AdminDashboard /></Guard>} />
          <Route path="users" element={<Guard roles={['ADMIN']}><UsersPage /></Guard>} />
          <Route path="orders" element={<Guard roles={['ADMIN', 'SUPPLIER']}><OrdersPage /></Guard>} />
          <Route path="backups" element={<Guard roles={['ADMIN']}><BackupsPage /></Guard>} />
        </Route>
        <Route path="*" element={<Navigate to={user ? homeFor(user.role) : '/login'} replace />} />
      </Routes>
    </>
  )
}
