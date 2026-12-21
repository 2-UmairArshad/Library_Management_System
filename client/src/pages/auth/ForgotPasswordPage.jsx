import { useState } from 'react'
import { Link } from 'react-router-dom'
import toast from 'react-hot-toast'
import AuthLayout from '../../layouts/AuthLayout'
import api, { apiError } from '../../api/client'

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('')

  async function onSubmit(e) {
    e.preventDefault()
    try {
      await api.post('/auth/forgot-password', { email })
      toast.success('If the account is eligible, a reset link was issued. Check the server console if SMTP is not configured.')
    } catch (err) {
      toast.error(apiError(err))
    }
  }

  return (
    <AuthLayout title="Forgot password" subtitle="We will email a 30-minute reset link for verified accounts.">
      <form className="space-y-4" onSubmit={onSubmit}>
        <label className="block text-sm font-medium">Email
          <input className="input mt-1" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </label>
        <button className="btn-primary w-full">Send reset link</button>
      </form>
      <p className="mt-4 text-sm"><Link to="/login" className="underline">Back to sign in</Link></p>
    </AuthLayout>
  )
}
