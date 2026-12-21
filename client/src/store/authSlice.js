import { createSlice } from '@reduxjs/toolkit'

const authSlice = createSlice({
  name: 'auth',
  initialState: { user: null, bootstrapped: false },
  reducers: {
    setUser(state, action) {
      state.user = action.payload
      state.bootstrapped = true
    },
    clearUser(state) {
      state.user = null
      state.bootstrapped = true
    },
  },
})

export const { setUser, clearUser } = authSlice.actions
export default authSlice.reducer
