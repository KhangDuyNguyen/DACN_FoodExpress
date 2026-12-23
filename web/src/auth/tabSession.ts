// Each tab keeps its original session until an explicit login or logout in that tab.
export function createTabSession(storage: Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>) {
  let current = storage.getItem('token')
  const isCurrent = () => current === storage.getItem('token')
  return {
    token: () => current,
    isCurrent,
    owns(header: unknown) {
      return isCurrent() && (current ? header === 'Bearer ' + current : header == null)
    },
    replace(next: string | null) {
      if (!isCurrent()) return false
      if (next === null) storage.removeItem('token')
      else storage.setItem('token', next)
      current = next
      return true
    },
  }
}
