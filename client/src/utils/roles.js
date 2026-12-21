export const HOME = {
  USER: '/app/dashboard',
  LIBRARIAN: '/app/books',
  LIBRARIAN_ASSISTANT: '/app/books',
  ADMIN: '/app/admin',
  SUPPLIER: '/app/orders',
}

export function homeFor(role) {
  return HOME[role] || '/login'
}

export function passwordScore(password) {
  let score = 0
  if (!password) return 0
  if (password.length >= 8) score += 1
  if (/[A-Z]/.test(password)) score += 1
  if (/[0-9]/.test(password)) score += 1
  if (/[^A-Za-z0-9]/.test(password)) score += 1
  return score
}

export function formatDate(value) {
  if (!value) return '—'
  return new Date(value).toLocaleString()
}

export function pkr(value) {
  const n = Number(value || 0)
  return `PKR ${n.toLocaleString()}`
}
