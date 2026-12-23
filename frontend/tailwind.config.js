/** @type {import('tailwindcss').Config} */
export default {
  darkMode: 'class',
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        leaf: {
          DEFAULT: '#1B6B38',
          dark: '#124B27',
          light: '#2A8F4E',
          soft: '#E6F4EC',
        },
        harvest: {
          DEFAULT: '#E59F24',
          dark: '#B87A10',
          soft: '#FDF3DC',
        },
        chilli: {
          DEFAULT: '#C93B2B',
          soft: '#FCEAE8',
        },
        cream: '#FAF6EC',
        parchment: '#F1E9D6',
        soil: '#2B2118',
        bark: '#6A5A4B',
        canopy: {
          bg: '#0F1912',
          card: '#16241B',
          border: '#253B2D',
        },
      },
      fontFamily: {
        sans: [
          '"Plus Jakarta Sans"',
          '"Noto Sans Sinhala"',
          '"Noto Sans Tamil"',
          'system-ui',
          'sans-serif',
        ],
      },
      boxShadow: {
        harvest: '0 10px 30px -10px rgba(27, 107, 56, 0.16)',
        card: '0 4px 18px -4px rgba(43, 33, 24, 0.08)',
      },
      keyframes: {
        sprout: {
          '0%': { opacity: '0', transform: 'translateY(10px) scale(0.97)' },
          '100%': { opacity: '1', transform: 'translateY(0) scale(1)' },
        },
      },
      animation: {
        sprout: 'sprout 0.28s cubic-bezier(0.16, 1, 0.3, 1)',
      },
    },
  },
  plugins: [],
};
