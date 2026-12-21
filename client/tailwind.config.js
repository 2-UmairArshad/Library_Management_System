/** @type {import('tailwindcss').Config} */
export default {
  darkMode: 'class',
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      fontFamily: {
        sans: ['Montserrat', 'ui-sans-serif', 'system-ui'],
      },
      colors: {
        navy: '#1E2A5A',
        gold: '#C9A227',
        ivory: '#FAF7F0',
      },
      boxShadow: {
        card: '0 10px 30px rgba(30, 42, 90, 0.08)',
      },
    },
  },
  plugins: [],
}
