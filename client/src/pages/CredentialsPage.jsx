import { useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import toast from 'react-hot-toast'
import api, { apiError } from '../api/client'
import { setUser } from '../store/authSlice'
import { PasswordInput } from '../components/ui'

export default function CredentialsPage() {
  const user = useSelector((s) => s.auth.user)
  const dispatch = useDispatch()
  const [form, setForm] = useState({
    name: user?.name || '',
    email: user?.email || '',
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  })

  async function onSubmit(e) {
    e.preventDefault()
    try {
      const { data } = await api.put('/auth/credentials', form)
      dispatch(setUser(data.data))
      toast.success('Credentials updated')
    } catch (err) {
      toast.error(apiError(err))
    }
  }

  return (
    <form className="card mx-auto max-w-lg space-y-4 p-6" onSubmit={onSubmit}>
      <h1 className="text-2xl font-extrabold">Update credentials</h1>
      <label className="block text-sm">Name<input className="input mt-1" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required /></label>
      <label className="block text-sm">Email<input className="input mt-1" type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} required /></label>
      <PasswordInput id="current-password" label="Current password" labelClassName="block text-sm" className="input mt-1" value={form.currentPassword} onChange={(e) => setForm({ ...form, currentPassword: e.target.value })} autoComplete="current-password" />
      <PasswordInput id="new-password" label="New password" labelClassName="block text-sm" className="input mt-1" value={form.newPassword} onChange={(e) => setForm({ ...form, newPassword: e.target.value })} minLength={8} maxLength={16} autoComplete="new-password" />
      <PasswordInput id="confirm-password" label="Confirm password" labelClassName="block text-sm" className="input mt-1" value={form.confirmPassword} onChange={(e) => setForm({ ...form, confirmPassword: e.target.value })} autoComplete="new-password" />
      <button className="btn-primary">Save</button>
    </form>
  )
}
