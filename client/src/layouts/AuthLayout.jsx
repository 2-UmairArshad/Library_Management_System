import { BookOpen } from 'lucide-react'
import { motion } from 'framer-motion'

export default function AuthLayout({ title, subtitle, children }) {
  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      <div className="relative hidden overflow-hidden bg-navy p-12 text-white lg:flex lg:flex-col lg:justify-between">
        <div className="absolute inset-0 bg-gradient-to-br from-navy via-[#24356e] to-gold/40" />
        <div className="relative">
          <div className="mb-6 inline-flex rounded-2xl bg-white/10 p-3 backdrop-blur">
            <BookOpen />
          </div>
          <h1 className="text-4xl font-extrabold leading-tight">UET Academic Library</h1>
          <p className="mt-4 max-w-md text-white/80">Borrow, reserve, and manage collections with a calm, modern campus experience.</p>
        </div>
        <p className="relative text-sm text-white/70">Library Management System · Semester Project</p>
      </div>
      <div className="flex items-center justify-center p-6">
        <motion.div initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} className="card w-full max-w-md p-8 backdrop-blur">
          <h2 className="text-2xl font-extrabold">{title}</h2>
          {subtitle && <p className="mt-1 text-sm text-slate-500">{subtitle}</p>}
          <div className="mt-6">{children}</div>
        </motion.div>
      </div>
    </div>
  )
}
