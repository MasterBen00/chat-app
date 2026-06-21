import { useDark, useToggle } from '@vueuse/core'

// Toggles the `.dark` class on <html>; main.css keys all theme tokens off it.
const isDark = useDark({
  selector: 'html',
  attribute: 'class',
  valueDark: 'dark',
  valueLight: '',
  storageKey: 'chat.theme',
})
const toggleDark = useToggle(isDark)

export function useTheme() {
  return { isDark, toggleDark }
}
