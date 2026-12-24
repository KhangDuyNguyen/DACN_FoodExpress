import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState, type ReactNode } from 'react'
import { fetchMe, type AuthResponse } from '../api/auth'
import { AuthContext } from './AuthContext'

import { tabSession } from '../api/client'

function clearDraft() {
  try { sessionStorage.removeItem('addressDraft') } catch { /* Storage disabled. */ }
}

// Giu trang thai dang nhap cho ca web.
// Tai lai trang: con token trong localStorage thi goi /users/me de lay lai thong tin user.
export default function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const [token, setToken] = useState<string | null>(() => tabSession.token())

  const [changed, setChanged] = useState(false)
  useEffect(() => {
    function checkSession() {
      if (tabSession.isCurrent()) return
      clearDraft()
      setChanged(true)
      queryClient.clear()
    }
    window.addEventListener('storage', checkSession)
    window.addEventListener('pageshow', checkSession)
    checkSession()
    return () => {
      window.removeEventListener('storage', checkSession)
      window.removeEventListener('pageshow', checkSession)
    }
  }, [queryClient])

  const meQuery = useQuery({
    queryKey: ['me'],
    queryFn: fetchMe,
    enabled: token !== null && !changed,
    retry: false,
    staleTime: Infinity,
  })

  function login(res: AuthResponse) {
    if (!tabSession.replace(res.token)) return
    clearDraft()
    queryClient.clear()
    queryClient.setQueryData(['me'], res.user)
    setToken(res.token)
  }

  function logout() {
    if (!tabSession.replace(null)) return
    clearDraft()
    // Chi nhanh dang chon cua chu quan (MerchantBranchContext): khong xoa thi chu quan khac dang nhap
    // tren cung trinh duyet se thay quan cua nguoi truoc, goi API bi 403.
    localStorage.removeItem('selectedBranch')
    // Xoa het du lieu da tai (thong tin user, gio hang...), de nguoi dang nhap sau khong thay du lieu cua nguoi truoc
    queryClient.clear()
    setToken(null)
  }

  if (changed) {
    return (
      <div className="py-16 text-center text-gray-600" role="alert">
        <p>Phiên đăng nhập đã thay đổi. Tải lại trang để tiếp tục.</p>
        <button type="button" className="mt-3 text-orange-700 underline" onClick={() => window.location.reload()}>
          Tải lại trang
        </button>
      </div>
    )
  }

  const value = {
    user: token ? (meQuery.data ?? null) : null,
    token,
    loading: token !== null && meQuery.isLoading,
    login,
    logout,
  }

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
