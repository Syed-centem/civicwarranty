/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        civic: {
          navy: '#0f172a',
          slate: '#1e293b',
          amber: '#d97706',
          emerald: '#059669',
        },
      },
    },
  },
  plugins: [],
}
