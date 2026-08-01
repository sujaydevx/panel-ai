/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    // We completely overwrite the colors object to ENFORCE the 6 strict hex codes.
    // No default Tailwind colors (like blue-500 or red-500) will be available.
    colors: {
      transparent: 'transparent',
      current: 'currentColor',
      bg: '#1B1E24',           // near-charcoal background
      text: '#F5F4F1',         // warm off-white for text/cards
      accent: '#3D5A73',       // muted slate blue, primary accent
      active: '#C4762B',       // restrained amber, recording state ONLY
      muted: '#7A8A99',        // cool gray for secondary text, metadata
      success: '#2E7D5B',      // muted forest green, final verdict ONLY
    },
    extend: {
      fontFamily: {
        sans: ['Inter', 'sans-serif'], // Body
        display: ['"General Sans"', 'sans-serif'], // Headers/Display
        mono: ['"JetBrains Mono"', 'monospace'], // Data/Metadata
      },
      animation: {
        'breath': 'breath 4s ease-in-out infinite',
      },
      keyframes: {
        breath: {
          '0%, 100%': { transform: 'scale(1)', opacity: 0.5 },
          '50%': { transform: 'scale(1.1)', opacity: 0.8 },
        }
      }
    },
  },
  plugins: [],
}
