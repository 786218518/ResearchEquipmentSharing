import { reactive } from 'vue'

const state = reactive({
  items: []
})

let nextId = 1

export function useToast() {
  function push(message, type = 'info', duration = 3200) {
    const id = nextId++
    state.items.push({ id, message, type })
    window.setTimeout(() => {
      remove(id)
    }, duration)
  }

  function remove(id) {
    const idx = state.items.findIndex((item) => item.id === id)
    if (idx >= 0) state.items.splice(idx, 1)
  }

  return {
    state,
    success: (msg) => push(msg, 'success'),
    error: (msg) => push(msg, 'error', 4200),
    info: (msg) => push(msg, 'info'),
    remove
  }
}
