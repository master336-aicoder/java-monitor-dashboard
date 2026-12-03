let container = null

function ensureContainer () {
  if (container) return container
  container = document.createElement('div')
  container.className = 'toast-stack'
  document.body.appendChild(container)
  return container
}

export function toast (message, variant = 'info') {
  const host = ensureContainer()
  const el = document.createElement('div')
  el.className = `toast-item toast-${variant}`
  el.textContent = message
  host.appendChild(el)
  setTimeout(() => {
    el.classList.add('out')
    setTimeout(() => el.remove(), 220)
  }, 2600)
}