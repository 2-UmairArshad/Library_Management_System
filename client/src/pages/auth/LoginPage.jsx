import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useDispatch } from 'react-redux'
import toast from 'react-hot-toast'
import AuthLayout from '../../layouts/AuthLayout'
import api, { apiError } from '../../api/client'
import { setUser } from '../../store/authSlice'
import { homeFor } from '../../utils/roles'
import { PasswordInput } from '../../components/ui'

export default function LoginPage() {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [loading, setLoading] = useState(false)
  const dispatch = useDispatch()
  const navigate = useNavigate()

  async function onSubmit(e) {
    e.preventDefault()
    setLoading(true)
    try {
      const { data } = await api.post('/auth/login', { email, password })
      dispatch(setUser(data.data))
      toast.success('Welcome back')
      navigate(homeFor(data.data.role))
    } catch (err) {
      toast.error(apiError(err))
    } finally {
      setLoading(false)
    }
  }

  return (
    <AuthLayout title="Sign in" subtitle="Use your library account to continue.">
      <form className="space-y-4" onSubmit={onSubmit}>
        <label className="block text-sm font-medium">Email
          <input className="input mt-1" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </label>
        <PasswordInput id="login-password" label="Password" className="input mt-1" value={password} onChange={(e) => setPassword(e.target.value)} required autoComplete="current-password" />
        <button className="btn-primary w-full" disabled={loading}>{loading ? 'Signing in…' : 'Sign in'}</button>
      </form>
      <div className="mt-4 flex justify-between text-sm">
        <Link to="/signup" className="text-navy underline dark:text-gold">Create account</Link>
        <Link to="/forgot-password" className="text-navy underline dark:text-gold">Forgot password</Link>
      </div>
    </AuthLayout>
  )
}
