import axios from 'axios'

const api = axios.create({
  baseURL: `${import.meta.env.VITE_API_URL || ''}/api/v1`,
  withCredentials: true,
})

api.interceptors.response.use(
  (res) => res,
  (error) => {
    if (error.response?.status === 401 && !window.location.pathname.startsWith('/login')) {
      window.dispatchEvent(new Event('lms:unauthorized'))
    }
    return Promise.reject(error)
  },
)

export function apiError(error) {
  return error.response?.data?.message || error.message || 'Request failed'
}

export default api
