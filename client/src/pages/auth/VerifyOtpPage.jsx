import { useEffect, useRef, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { useDispatch } from 'react-redux'
import toast from 'react-hot-toast'
import AuthLayout from '../../layouts/AuthLayout'
import api, { apiError } from '../../api/client'
import { setUser } from '../../store/authSlice'
import { homeFor } from '../../utils/roles'

export default function VerifyOtpPage() {
  const [params] = useSearchParams()
  const email = params.get('email') || ''
  const [digits, setDigits] = useState(['', '', '', '', '', ''])
  const [seconds, setSeconds] = useState(15 * 60)
  const refs = useRef([])
  const dispatch = useDispatch()
  const navigate = useNavigate()

  useEffect(() => {
    const t = setInterval(() => setSeconds((s) => Math.max(0, s - 1)), 1000)
    return () => clearInterval(t)
  }, [])

  function onChange(i, value) {
    const v = value.replace(/\D/g, '').slice(-1)
    const next = [...digits]
    next[i] = v
    setDigits(next)
    if (v && i < 5) refs.current[i + 1]?.focus()
  }

  async function onSubmit(e) {
    e.preventDefault()
    try {
      const { data } = await api.post('/auth/verify-otp', { email, otp: digits.join('') })
      dispatch(setUser(data.data))
      toast.success('Account verified')
      navigate(homeFor(data.data.role))
    } catch (err) {
      toast.error(apiError(err))
    }
  }

  async function resend() {
    try {
      await api.post('/auth/resend-otp', { email })
      setSeconds(15 * 60)
      toast.success('OTP resent')
    } catch (err) {
      toast.error(apiError(err))
    }
  }

  const mm = String(Math.floor(seconds / 60)).padStart(2, '0')
  const ss = String(seconds % 60).padStart(2, '0')

  return (
    <AuthLayout title="Verify OTP" subtitle={`Enter the 6-digit code sent for ${email}`}>
      <form onSubmit={onSubmit} className="space-y-4">
        <div className="flex justify-between gap-2">
          {digits.map((d, i) => (
            <input
              key={i}
              ref={(el) => { refs.current[i] = el }}
              className="input h-12 text-center text-lg"
              value={d}
              onChange={(e) => onChange(i, e.target.value)}
              inputMode="numeric"
              aria-label={`Digit ${i + 1}`}
            />
          ))}
        </div>
        <p className="text-sm text-slate-500">Code expires in {mm}:{ss}</p>
        <button className="btn-primary w-full" disabled={seconds === 0}>Verify and continue</button>
        <button type="button" className="btn-ghost w-full" onClick={resend}>Resend OTP</button>
      </form>
    </AuthLayout>
  )
}
