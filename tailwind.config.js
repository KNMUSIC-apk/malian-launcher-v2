/** @type {import('tailwindcss').Config} */
export default {
  content: ['./src/renderer/**/*.{ts,tsx,html}'],
  theme: {
    extend: {
      colors: {
        ink: '#0b0e14',
        panel: '#11161f',
        accent: '#10b981'
      }
    }
  },
  plugins: []
}
