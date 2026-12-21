import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import toast from 'react-hot-toast'
import AuthLayout from '../../layouts/AuthLayout'
import api, { apiError } from '../../api/client'
import { passwordScore } from '../../utils/roles'
import { PasswordInput } from '../../components/ui'

export default function SignupPage() {
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const navigate = useNavigate()
  const score = passwordScore(form.password)

  async function onSubmit(e) {
    e.preventDefault()
    if (form.password.length < 8 || form.password.length > 16) {
      toast.error('Password must be 8 to 16 characters')
      return
    }
    try {
      await api.post('/auth/register', form)
      toast.success('Check the server console for your OTP')
      navigate(`/verify-otp?email=${encodeURIComponent(form.email)}`)
    } catch (err) {
      toast.error(apiError(err))
    }
  }

  return (
    <AuthLayout title="Create account" subtitle="Self-registration creates a member account.">
      <form className="space-y-4" onSubmit={onSubmit}>
        <label className="block text-sm font-medium">Name
          <input className="input mt-1" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
        </label>
        <label className="block text-sm font-medium">Email
          <input className="input mt-1" type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} required />
        </label>
        <PasswordInput id="signup-password" label="Password" className="input mt-1" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} required minLength={8} maxLength={16} autoComplete="new-password" />
        <div className="h-2 overflow-hidden rounded-full bg-slate-200">
          <div className="h-full bg-gold transition-all" style={{ width: `${score * 25}%` }} />
        </div>
        <button className="btn-primary w-full">Sign up</button>
      </form>
      <p className="mt-4 text-sm"><Link to="/login" className="underline">Already have an account?</Link></p>
    </AuthLayout>
  )
}
