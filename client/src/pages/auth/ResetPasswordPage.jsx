import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import toast from 'react-hot-toast'
import AuthLayout from '../../layouts/AuthLayout'
import api, { apiError } from '../../api/client'
import { PasswordInput } from '../../components/ui'

export default function ResetPasswordPage() {
  const [params] = useSearchParams()
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirm] = useState('')
  const navigate = useNavigate()

  async function onSubmit(e) {
    e.preventDefault()
    try {
      await api.post('/auth/reset-password', { token: params.get('token'), password, confirmPassword })
      toast.success('Password reset')
      navigate('/login')
    } catch (err) {
      toast.error(apiError(err))
    }
  }

  return (
    <AuthLayout title="Reset password">
      <form className="space-y-4" onSubmit={onSubmit}>
        <PasswordInput id="reset-password" label="New password" className="input mt-1" value={password} onChange={(e) => setPassword(e.target.value)} required minLength={8} maxLength={16} autoComplete="new-password" />
        <PasswordInput id="reset-confirm-password" label="Confirm password" className="input mt-1" value={confirmPassword} onChange={(e) => setConfirm(e.target.value)} required autoComplete="new-password" />
        <button className="btn-primary w-full">Update password</button>
      </form>
      <p className="mt-4 text-sm"><Link to="/login" className="underline">Back to sign in</Link></p>
    </AuthLayout>
  )
}
